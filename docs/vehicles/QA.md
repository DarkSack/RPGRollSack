# RPGRoll-Vehicles — Pruebas

## Auditoría y 1.0.2 (2026-12-30)

Se leyó el módulo entero (código, YAML, idiomas y permisos). Cada fallo se repitió primero con la 1.0.1 y después con la 1.0.2, en Paper 26.1.2 con RPGRoll-Items y
RPGRoll-Extras instalados, que hasta ahora no estaban en el banco.

| Prueba | 1.0.1 | 1.0.2 |
|---|---|---|
| `ascensor`: la grúa coge un elevador de Extras | Suelta su objeto y además se lleva el bloque | Suelta su objeto y no se lleva nada |
| `grua_llena`: lo mismo con la bodega llena | Suelta el objeto y el elevador sigue en pie | No toca nada |
| `shulker`: el volquete vuelca una shulker en otra | Entra | Se queda en la bodega, «sin sitio» |
| `chunk`: cuatro máquinas en un chunk y una más en el de al lado, colocada desde el lleno | No deja | Deja |
| `ranura.js`: quitar del archivo la ranura de la herramienta puesta | Clavada, 54 excepciones en segundos | Anda y la herramienta se saca |
| `mena_fuerte`: mena de pico de diamante con la máquina de demolición | Sin medir: la prueba no llegó a colocar la máquina | La pica |
| `VehicleListenerTest`: `rpgvehicles.limit.*` | Leído en el código: daba -1 | PASS |
| `menas` y `mena_dura`: menas de Items con la perforadora ligera | PASS | PASS |
| Grúas, horquillas, volquetes, cabrestante, demolición y excavadora hidráulica | — | PASS |

Las pruebas nuevas están en `auditoria.js`; `menas` y las demás piden Items con dos menas de prueba, de nivel 2 y 3. `ranura.js` recarga el plugin y baja a todos los
pilotos: va sola.

Queda como está: la ficha de una máquina cuyo ítem se destruyó no se borra nunca. Ocupa una fila y no se ve.

Jar de venta: RPGRoll-Vehicles-1.0.2, SHA-256 `abeff7c51ccc95a45a211004a87a9fd6fee7f1c5c6fede3b270321bdf49d3dba`. Sus clases son las mismas que se probaron con
RPGRoll-Utilities 1.2.0, salvo las dos de la licencia. Sin clave se niega a arrancar.

Sin probar: el cliente (no cambia nada que se vea), el jar de venta con una licencia y el servidor main.

## 1.0.1 en la tienda (2026-12-29)

| Jar | SHA-256 |
|---|---|
| RPGRoll-Vehicles-1.0.1 | `d371d440694cbd501e5d454c786d5c71eea3b700f7085a8d380729d25bd99855` |

| Prueba | Resultado |
|---|---|
| Suite de `vehicles` | PASS. Nueva: `VehicleBodyTest` (las cajas cubren el largo de todas las máquinas y no sobresalen) |
| `clic.js`: clic de lado en la punta de delante, el medio y la de detrás, con la máquina quieta y tras conducirla y girarla | PASS: las 34 de cuerpo largo, 204 clics |
| `cajas.js` | PASS: las mismas cajas al descargar y volver a cargar el chunk, un solo cuerpo tras un `/kill`, y al recogerla desde atrás no queda ninguna |
| Plantas, volquete, carretilla, grúa móvil, grúa torre, remolque, colocadora de bloques y coches | PASS |
| `carga-coches.js` | 20 utilitarios, 0,83 ms por tick; 20 deportivos, 0,76; 100 aparcados, 0,31 |
| Cliente 26.3 en Paper 26.3 | PASS: se sube desde la rueda de atrás al transportador de carga, la colocadora de bloques, el camión minero, la cisterna y el utilitario |

El doble tras un `/kill` ya estaba en la 1.0.0: salió porque la prueba de los coches limpia pantallas sueltas con ese comando.

Sin probar: el jar de venta con una licencia (solo cambia la marca de desarrollo) y el anticheat Grim.

## 1.0.0 en la tienda (2026-12-29)

Jars de venta compilados sin modo de desarrollo desde una copia limpia de `d73dbebf` (`DEV_BUILD = false`, identificador `vehicles`):

| Jar | SHA-256 |
|---|---|
| RPGRoll-Vehicles-1.0.0 | `9b901b3c3bbd5ac86ed0a445c76075a46bcb20b8fb69bc368c21e6d440009545` |
| RPGRoll-Utilities-1.2.0 | `0082e89a1a44390a196ff6540e182ae290a914ffb9b348defdcad664b1b42529` |
| RPGRoll-Lib-1.1.21 | `5e607e2bc715538d40ad85f72b5bab7499ef3b1b6e5e791995c56d18fb9f4547` |

| Prueba | Resultado |
|---|---|
| Suites de `vehicles`, `utilities` y `common` | PASS |
| Bots en Paper 26.1.2 con la Lib 1.1.21, jars de desarrollo | PASS: aplanadora, taladora, camión minero, excavadora hidráulica, trituradora de mandíbula, pavimentadora, rodillo de pintar, cuesta, utilitario, acompañante, bocina, pintura y rayas. Con el equipo cargado el utilitario midió 16,1 b/s y la prueba del acompañante no encontró el coche; solas, las dos PASS (13,8 b/s) |
| Jars de venta sin clave, Paper 26.3 | Se desactivan los dos y dicen dónde va la clave |
| Jars de venta con una licencia de prueba, Paper 26.3 | Utilities 1.1.1 arranca; al cambiar a la 1.2.0 guarda una copia, migra a la versión 7 y Vehicles carga 64 vehículos y 166 módulos. La base no tenía dispositivos |
| Descarga como comprador | Los dos jars, idénticos a los probados; un producto no cubierto, 403; con la licencia anulada, 403 |
| Ficha pública | Bien en los tres idiomas, con sus nueve imágenes |
| GriefPrevention 16.18.7, Paper 26.1.2, con un terreno de otro jugador | PASS: no se coloca dentro, no pica ni rellena un solo bloque del terreno y sigue bien fuera |
| Cliente 26.3 sobre Paper 26.1.2-74 con ViaVersion 5.12.3 y GriefPrevention | PASS: paquete, colocar, subir, bajar y paneles; el deportivo a 20 b/s, la perforadora con 48 bloques picados y la hidráulica con 16 de tierra; 20 TPS y sin errores |
| Las 64 máquinas en el cliente 26.3, una por una, en ese mismo servidor | PASS: todas se colocan, se montan y hacen su trabajo (la vagoneta, tirada por la locomotora). Cargan, vuelcan, talan, pavimentan, izan y posan, y las diez plantas sacan su producto; sin errores en el servidor |

Conocido: mientras se empuja contra un terreno ajeno con la herramienta encendida, GriefPrevention repite su aviso en el chat (14 veces en 10 s).

Sin probar: un pago de verdad, MySQL y el anticheat Grim.

## 0.1.0, carreteras y coches (2026-12-28)

Pruebas nuevas en `coches.js` (las carga `tierras.js`), `cortes-coches.js` y `carga-coches.js`.

| Prueba | Resultado |
|---|---|
| Java | PASS. Nuevas: `MarkMathTest` (una raya corta cada bloque una vez, también en diagonal; romper el medio deja dos), `CarOptionsTest` (pintura, acompañantes, raya, luces y vista comparten un número y ninguno toca a otro), y en `CatalogTest` los asientos, el color y que las ruedas de calle solo entren en coches |
| `sedan`, `sports_car`, `pickup`, `van` | PASS: 14,3, 20,3, 12,8 y 12,3 bloques por segundo en asfalto; 5,9, 5,0, 8,9 y 5,9 en el campo |
| `coche` | PASS: un desconocido no sube, con «todos» sí; el acompañante no conduce ni abre el panel, va a 0,23 bloques de su asiento como mucho y baja junto a su puerta; bocina, pintura y no se recoge con alguien dentro |
| `cuesta` | PASS: losas enteras y la rampa del escalón |
| `tambor` | PASS: sin crudo no mezcla; cuatro mezclas dan 128 losas y gastan lo suyo |
| `rayas`, `rayas_tipos` | PASS: pinta lo que recorre con un tinte cada 8 bloques, no repite sobre lo pintado, al romper un bloque se va exactamente ese, y sin tinte o fuera de la carretera no pinta |
| `rodillo` | PASS: pinta, cambia, borra, gasta su tinte y se niega sin tinte o en suelo que no es carretera |
| Zona ajena, con `zona.jar` | PASS: la raya acaba en el borde (z 16,85 de 17), y el rodillo no pinta dentro ni a caballo del límite, sin gastar tinte. Las demás pruebas de zona ajena, también |
| `cortes-coches.js`: apagar de golpe con un coche y su acompañante en marcha y una pintalíneas pintando | 6 cortes con SQLite y 4 con MariaDB 11.8: un coche y una pintalíneas, el mismo color, y nunca más tinte del que había |
| `carga-coches.js` | 20 utilitarios a la vez, 0,90 ms por tick de este plugin (2,3 en el peor 1 %); 20 deportivos, 0,52; 100 aparcados, 0,09 |
| Las demás máquinas y los trabajadores | PASS. Lo que falló en la tanda larga se repitió aparte y pasa: eran restos del banco o tirones de carga |
| Cliente 26.3 | Visto: los cuatro coches por delante y por detrás, el acompañante a 20 bloques por segundo, el panel propio, la cámara más lejos, la cuesta a 14 sin frenar, los faros y pilotos de noche, las tres rayas, seis de las siete marcas del rodillo y su menú. Todo va liso, y la pintura sigue tras reiniciar el servidor |

Al verlo en el cliente se arregló: una rendija bajo las puertas de la furgoneta, una línea gris en el portón de la camioneta, el rodillo al revés en la mano y los
nombres de las marcas en minúscula.

Sin ver en el cliente: la flecha a la derecha, la bocina, un acompañante con otro jugador al volante (se vio con un coche que se conduce solo) y conducir la
camioneta y la furgoneta. Sin probar: `excavador_hondo_ancho` con estos cambios (`excavador_hondo` y `excavador_worldguard`, sí) y MySQL (sí MariaDB).

Fallos que salieron y se arreglaron: las ruedas de coche encajaban en cualquier máquina con ruedas, y al subir un escalón, una de las cinco losas de la
rampa salía a veces entera (una de cada seis pasadas).

Trampas del banco: `fill` y `setblock` no avisan a los plugins, así que dejan pintura en el aire hasta que el chunk se recarga y tuberías fantasma donde
luego un cofre no funciona. Y mineflayer no actualiza la posición de una máquina que otra ha movido: el bot tiene que alejarse y volver.

## 0.1.0, los excavadores (2026-12-28)

Pruebas nuevas en `excavador.js` (las carga `tierras.js`), `cortes-excavador.js` y `carga-excavador.js`. Se cava en una meseta de 20 de alto: el mundo del
banco es plano y no tiene fondo.

| Prueba | Resultado |
|---|---|
| Java, `QuarryTest` | Cada columna se encuentra mire a donde mire; la rampa baja un escalón cada dos bloques, tres si la máquina es grande, y llega al fondo |
| `excavador` | PASS: hoyo de 16 × 17 × 4 en 303 s; 1028 bloques de 1028, ni uno de más, todos en el cofre; queda la rampa; vuelve a su sitio mirando igual |
| `excavador_para` | PASS: sube del fondo al pararlo y con poca energía, avisa, dice las capas que lleva y sigue por donde iba; si muere, otro la recoge y acaba (516 de 516) |
| `excavador_peligros` | PASS: lava, agua, un cofre y obsidiana siguen; quita el bulto y el árbol; el resto, hasta el fondo; no se encierra |
| `excavador_lleno` | PASS: sin cofre para al llenarse y avisa; con cofre sigue |
| `excavador_otras` | PASS: la mini, la de ruedas y la de orugas; todo lo cavado está en el cofre |
| `excavador_hondo_ancho` | PASS: 24 × 17 × 9 en 1057 s, ni un bloque de más ni de menos |
| `excavador_hondo` | PASS: 24 × 9 × 9 en 518 s; desde la capa 7 deja 78 de 1674 bloques al pie de la rampa, donde no llega el brazo, y avisa |
| `excavador_worldguard`, con WorldGuard 7.0.18 y WorldEdit 7.4.6 | PASS: región intacta, cava todo lo libre y avisa una vez, sin un mensaje de WorldGuard por bloque |
| `excavador_ajeno`, con `zona.jar` | PASS: ni un bloque de los protegidos, avisa y cava todo lo libre |
| `cortes-excavador.js`: apagar de golpe mientras cava | 4 cortes: 5046 bloques de 5046 en los cuatro (terreno, bodega y cofre), y sigue solo tras cada arranque. Al irse el jefe vuelve a casa y espera |
| Lo mismo con los datos en MariaDB 11.8 | 4 cortes: 5046 de 5046 en los cuatro |
| `carga-excavador.js` | De media, 10 a la vez cuestan 1,60 ms por tick de este plugin y 20 a la vez, 2,24; en el peor 1 %, 3,6 y 5,5. Siempre a 20 TPS |
| Otra vez con el piloto nuevo | PASS: siete del talador, cuatro del perforista, la procesadora forestal y las excavadoras con un jugador |
| Cliente 26.3 | Visto: el botón, el menú y sus dibujos, elegir el cofre, contratar, el brazo cavando y el hoyo por capas. El trabajador va dentro, pero no se ve: el cristal de la cabina es opaco en todas las máquinas |

Fallos que salieron y se arreglaron: se quedaba encima de la columna que dejaba por la lava y cavaba alrededor hasta no poder bajar (ahora comprueba la
vuelta antes de cada capa); girada, una esquina trepaba por el lado de la rampa y luego se quedaba sin apoyo; la de orugas no cabía en una rampa tan
empinada, y junto a una zona protegida dejaba sin cavar bloques libres, porque solo preguntaba por el del centro de cada palada.

El brazo elige ahora la palada que más coge por lo que tarda en llegar, y no solo la más llena. Con obstáculos en medio sigue yendo más despacio, porque
tiene que rodearlos: `excavador_peligros`, 1411 bloques en 596 s (2,4 por segundo; en uno limpio, 3,4).

Sin probar: más de 20 a la vez, una skin puesta, MySQL (sí MariaDB), hoyos de más de 9 capas y máquinas de otros con medidas raras.

## 0.1.0, los taladores (2026-12-28)

Pruebas nuevas en `talador.js` (las carga `tierras.js`), `cortes-talador.js` y `carga-talador.js`.

| Prueba | Resultado |
|---|---|
| Java, `FloodTest` | Rodea sin comerse esquinas, sube uno y no dos, elige el camino corto y acaba aunque no lo haya |
| `talador` | PASS: cinco árboles con un muro y una casa de troncos en medio en 45 s; 27 troncos son 27 en el cofre; cinco brotes; casa y muro enteros; vuelve a su sitio mirando igual; después tala el que crece |
| `talador_para` | PASS: al pararlo acaba el árbol y vuelve; con poca energía vuelve y avisa; con energía acaba lo que dejó a medias |
| `talador_rodeos` | PASS: rodea agua, un pozo y un árbol tapiado, que deja; no toca el que está fuera de la zona |
| `talador_monte` | PASS: sube y baja escalones; si el trabajador muere la máquina se queda quieta y otro la recoge |
| `talador_grandes` | PASS: roble oscuro, roble grande, abeto gigante y acacia; 163 troncos de 163 en el cofre |
| `talador_especies` | PASS: cerezo, jungla, jungla gigante, pino, azalea y roble pálido; 183 troncos, ninguno en pie |
| `talador_casa` | PASS: un árbol cuyas hojas tocan una casa de troncos y un poste: se lleva el árbol; la casa, 96 de 96, y el poste, 6 de 6 |
| `talador_ajeno`, con `zona.jar` | PASS: ni un tronco ni una hoja de los protegidos, avisa y sigue con lo libre |
| `cortes-talador.js`: apagar de golpe mientras trabaja | 4 cortes: sigue solo tras cada arranque, y al final 50 troncos de 50 en el cofre |
| `carga-talador.js` | 10 taladores a la vez: 1,61 ms por tick de este plugin de media, 5 en el peor 1 % (parados, 0,10) |
| Cliente 26.3 | PASS: botón y menú dibujados, elegir el barril, empezar desde el asiento, contratarlo, verlo talar, replantar, descargar y volver. Capturas `talador-*.jpg` |

Fallos que salieron en el cliente y se arreglaron: el menú enseñaba la perforadora y sus túneles (ahora tiene su propio fondo), y al trabajador le asomaba el
sombrero por detrás: el asiento de la taladora quedaba 0,4 bloques por detrás de su cabina, también para un jugador.

Y uno que cazaron los bots, que también afectaba a un jugador: si las hojas de un árbol tocaban una casa de troncos, la casa contaba como árbol y la
taladora se llevó 6 troncos. Ahora cada pie tiene que acabar en su propia copa (`Forester.crowned`).

Un corte a medio árbol puede dejar un tronco pelado, que ya no se reconoce como árbol.

Sin probar: más de 10 a la vez, una skin puesta, WorldGuard de verdad, MySQL, los manglares y los hongos del Nether (que no cuentan como árboles).

## 0.1.0, los perforistas (2026-12-28)

Con RPGRoll-Workers 1.1.15 sin cambios. Pruebas nuevas en `perforista.js` (las carga `tierras.js`), `cortes-perforista.js` y `carga-perforista.js`.

| Prueba | Resultado |
|---|---|
| Java, módulo entero | PASS, con `FanTest` y `MineJobTest` nuevas |
| `perforista` | PASS: tres galerías de 16 hasta el fondo en 55 s con el taladro industrial; 188 bloques cavados son 188 en el cofre; ni uno por encima del túnel; nadie le quita el volante; al acabar vuelve a su sitio y se baja |
| `perforista_para` | PASS: vuelve al pararlo, vuelve a empezar, con poca energía vuelve y avisa, con energía sigue; despedido ya no la lleva |
| `perforista_peligros` | PASS: deja la galería al dar con lava, un pozo o un cofre lleno; el cofre y la lava siguen intactos y la máquina no cae |
| `perforista_lleno` | PASS: sin cofre para al llenarse y avisa; con cofre sigue; si el trabajador muere la máquina se queda quieta y otro la recoge por donde iba |
| `perforista_ajeno`, con `zona.jar` | PASS: de los 1200 bloques protegidos no toca ninguno, avisa y sigue con lo libre |
| `cortes-perforista.js`: apagar de golpe mientras cava | 4 cortes: 1887 de 1887 bloques en los cuatro (roca, bodega y cofre), y sigue solo tras cada arranque. Al irse el jefe vuelve a casa y espera |
| `carga-perforista.js` | 10 perforistas trabajando a la vez: 1,14 ms por tick de este plugin (parados, 0,16) |
| `perforista_dentro` | PASS: empezar desde el asiento te baja y arranca |
| Cliente 26.3 | PASS: el botón y el menú dibujados, la zona marcada en el mundo, elegir el barril, contratarlo, verlo subir, cavar, volver, descargar y bajarse al acabar. Capturas `perforista-*.jpg` |

Fallos que salieron en el cliente y se arreglaron: empezar desde el asiento pedía bajarse y repetir, y al trabajador le asomaban el sombrero y los pies de
la cabina (ahora encoge mientras conduce).

Mientras conduce no se le puede apuntar para despedirlo: se para antes en el panel. Un trabajador con skin no encoge, y asoma un poco. Un aldeano libre
puede tomar por su cuenta un oficio del juego si tiene al lado un barril u otro puesto; solo le cambia la ropa.

Sin probar: más de 10 a la vez, una skin puesta, WorldGuard de verdad y MySQL.

## 0.1.0, los maquinistas de RPGRoll-Workers (2026-12-27)

Con RPGRoll-Workers 1.1.15 sin cambios. Pruebas nuevas en `plantas.js` (las carga `tierras.js`), `cortes-maquinista.js` y `carga-maquinista.js`.

| Prueba | Resultado |
|---|---|
| Java | 48 pruebas, 0 fallos: qué hace primero, y los cofres elegidos se guardan y se leen |
| `maquinista` | PASS: se eligen los dos cofres desde el menú; sin contratar no trabaja; contratado lleva el material, la enciende y la vacía; 16 de hierro crudo son 32 de polvo, y no queda nada en su mano; despedido, no toca nada |
| `maquinista_clasifica` | PASS: trae lo del cofre de entrada y la clasificadora lo reparte |
| `maquinista_ajeno`, con `zona.jar` | PASS: no deja elegir un cofre protegido ni uno a más de 24 bloques, y el maquinista de otro no atiende tu planta |
| `cortes-maquinista.js`: apagar de golpe con él trabajando y nadie conectado | 4 cortes: 1728 de 1728 piezas en los cuatro. Tras cada arranque la vuelve a encender y sigue solo. El guion marcó en rojo dos cortes por exigir un vaciado en cada ventana, y en esas solo había tocado cargar; ya cuenta las dos cosas |
| `carga-maquinista.js` | 20 contratados sin plantas que atender, 3,3 ms por tick en todo el servidor; los mismos aldeanos sin contratar, 4,0; sin ellos, 2,4 |
| Cliente 26.3 | PASS: el botón del casco y su texto con los dos cofres, elegirlos, contratarlo, verlo ir y venir con el polvo en las manos y la planta trabajando. Capturas `maquinista-*.jpg` |

Fallos que salieron y se arreglaron:

- **Sin un jugador a menos de 32 bloques no hacía nada.** Paper congela a los aldeanos y nunca llegaba al cofre. Ahora el viaje cuenta su tiempo sin caminar.
- **Hacía viajes por cuatro piezas.** Tomaba el instante entre receta y receta por una planta parada.

Sin probar: 20 maquinistas trabajando a la vez, el sueldo con una economía de verdad (lo cobra Workers, igual que en los demás oficios) y WorldGuard.

## Unión con main (2026-12-27)

Con Utilities 1.2.0 sobre la 1.1.1 de la tienda, Lib 1.1.19 y Paper 26.1.2, en bases nuevas:

- Java: utilities 1580, utilities-machines 40, utilities-transport 14 y machines-vehicles 45, sin fallos. Extensión de VS Code: 36 de 36, con el
  esquema regenerado (cuatro tipos nuevos de este módulo).
- Bots: las 72 pruebas de máquinas de `tierras.js`, con las seis de regiones ajenas y `zona.jar`; `prueba`, `accesorios`, `brazo`, `extras` y `vista`, PASS.
- Cortes de golpe: 4 de 4 en una perforadora y 4 de 4 en dos plantas, sin perder ni duplicar una pieza.

- Actualizar un banco 26.3 con datos (Utilities 1.1.1 y cuatro máquinas puestas) a los jars unidos: las cuatro siguen, con su energía, y sin errores.
- `carga.js`: 20 excavando, 1,97 ms por tick de media; 100 aparcadas, 0,10 ms.

No se repitieron los cortes de las demás familias.

## 0.1.0, procesamiento: 10 máquinas y 24 módulos (2026-12-27)

Guiones nuevos: `plantas.js`, que carga `tierras.js`; `cortes-planta.js`; y `carga-planta.js`. El banco lleva ahora RPGRoll-Utilities-Machines, que trae las recetas.

| Prueba | Resultado |
|---|---|
| Trituradora de mandíbula | PASS: coge del cofre de delante solo lo que usa, saca por detrás, sigue sin piloto y gasta 2000 RE por receta, como la fija. Lo hecho no vuelve a entrar |
| Trituradora de impacto | PASS: 5 tandas en 9 segundos; lo hecho queda a la derecha del menú y se saca con un clic; no admite tierra |
| Molino, criba, separadora magnética, centrífuga, fundidora | PASS: sale lo de la receta, con las extras dentro de su tope y el líquido justo |
| Lavadora móvil | PASS: coge sola el agua que tiene delante |
| Planta de refinación con alambique | PASS: destila y la bomba lo pasa a un depósito de Utilities |
| Clasificadora | PASS: cada cosa al cofre que ya la tiene, el resto por detrás, y no toca los demás cofres |
| Dos trituradoras en cadena | PASS: 12 de adoquín acaban en 12 de arena |
| Encender desde el panel sin subir | PASS: se enciende y se apaga sin nadie dentro |
| Región ajena (`planta_ajena`) | PASS: no coge del cofre de otro |
| `cortes-planta.js`: apagar triturando y clasificando | PASS, 4 de 4: 1728 y 1729 piezas, ni una de más ni de menos |
| `carga-planta.js` | 50 plantas trabajando, 1,28 ms por tick de media y 3,26 en el percentil 99; 50 paradas, 0,06 ms |
| Regresión | PASS: `prueba.js`, `accesorios.js`, `brazo.js`, `extras.js` y doce máquinas de las otras cinco familias. `carga.js`: 20 excavando, 1,81 ms por tick de media |
| Cliente 26.3 | PASS: las diez por delante y por detrás; colocar, montar, encender desde la flecha del menú, verla trabajar sola, los dos depósitos y los 34 iconos. Capturas `proceso-*.jpg` |

Fallo que salió al montar la pista de prueba y se arregló: **con el cofre de detrás ya puesto, los camiones no cabían, y un bloque más atrás la cinta no
llegaba.** Ahora las cintas llegan al cofre pegado a la máquina y al que deja un bloque de hueco (`cofres_antes`, PASS).

Pedido de Sack al probarlas: **las máquinas tapaban mucho la vista en primera persona.** Medido desde el asiento, 24 de las 59 tapaban más del 60 %. Ahora a
quien conduce no se le manda lo que tapa: el botón de vista del panel recorre seis modos (`ViewMode`), y de serie queda un borde bajo de la cabina que
empieza a unos 25° por debajo del horizonte. `vista.js`, PASS en una planta y una excavadora: cada modo enseña al piloto las piezas que le tocan, los demás
la ven siempre entera y al bajar vuelve sola. El servidor no sabe si alguien juega en primera o en tercera persona; en tercera, lo suyo es «todo».

Límites: las recetas con dos líquidos distintos de entrada, o dos de salida, no se hacen. Tras un reinicio las plantas quedan apagadas. Solo trabajan con su
chunk cargado. Sin probar: WorldGuard de verdad, MySQL, recetas propias añadidas en Utilities y dos personas en el mismo menú. No se repitieron los
cortes de las entregas anteriores.

## 0.1.0, infraestructura: 8 máquinas y 20 módulos (2026-12-27)

Guiones nuevos: `infraestructura.js`, que carga `tierras.js`; `cortes-infra.js`; y `tanda.sh`, que pasa las pruebas generales cada una con su mundo limpio.

| Prueba | Resultado |
|---|---|
| Pavimentadora | PASS: cinco de ancho sin huecos, lo puesto más la bodega cuadra, no se hunde y se apaga sin material |
| Colocadora de bloques | PASS: muro de tres, puente sobre un foso de ocho que ella misma cruza, y una capa de suelo encima del suelo |
| Colocadora de tuberías | PASS: en recta y en curva no queda ninguna suelta; el arado las entierra a dos de hondo |
| Niveladora láser | PASS: corta un bulto de tres y rellena un hoyo de tres a la misma cota |
| Bomba de concreto | PASS: llena desde el borde un foso de 9×9×3, 243 de 243, sin derramar ni tocar otros bloques de la bodega |
| Mezcladora | PASS: 4 arena, 4 grava, un tinte y un cubo de agua dan 8; para sin agua y vuelca solo el concreto |
| Perforadora de pilotes | PASS: doce de hondo atravesando piedra, un hueco y agua; para en la roca madre; no se mueve mientras hinca |
| Zanjadora industrial | PASS: tres de ancho; lo sacado cuadra con la bodega |
| Región ajena (`region_colocar`, `region_verter`) | PASS: pavimenta y vierte en lo suyo hasta el borde y nada en lo del vecino |
| `cortes-infra.js`: apagar pavimentando y amasando | PASS, 3 de 3: nada aumenta. Tras un corte se puede perder suelo recién puesto |
| Regresión: `prueba.js`, `accesorios.js`, `brazo.js`, `extras.js`, y seis máquinas de tierra y transporte | PASS |
| `carga.js` | 20 excavando, 1,85 ms por tick de media (límite: 2 ms; otra vuelta dio 2,02) y 4,44 en el percentil 99; 100 aparcados, 0,09 ms |
| Cliente 26.3 | PASS: las ocho por delante y por detrás; pavimentar, verter, abrir zanja y tender un cable; el panel, la bodega y los avisos. Capturas `infra-*.jpg` |

Fallos que salieron y se arreglaron:

- **La bomba dejaba huecos.** Llenaba antes lo cercano y lo recién vertido cortaba el paso al resto. Ahora empieza por lo más lejano.
- **Manteniendo Espacio, el foso lleno rebosaba.** La altura se fija ahora al pulsar.
- **Desde el borde solo llenaba la mitad del ancho** (visto en el cliente). Ahora `width` cuenta el hueco entero.
- **Una casilla protegida paraba toda la fila.** Ahora se salta esa y no se vuelve a preguntar hasta que se apague, para no llenar el chat de avisos.
- **La bomba no decía que la zona era de otro.** Al mantener Espacio el aviso duraba un instante. Ahora se lee.
- **Mirar hacia delante apagaba el muro de detrás.** Con la herramienta en marcha, volver la vista ya no la cambia.

Límites: no coloca puertas, camas, cofres ni nada que ocupe dos huecos o guarde algo dentro, y tampoco arena ni grava. Un ítem con nombre o con datos
propios no se usa. Sin medir: varias máquinas colocando a la vez; el tope de bloques por tick es el mismo que al picar. Sin probar: WorldGuard de verdad,
MySQL y dos personas en la misma máquina. No se repitieron `cortes.js` ni `cortes-elevacion.js`.

## 0.1.0, elevación: 8 máquinas y 12 módulos (2026-12-26)

Guiones nuevos: `elevacion.js`, que carga `tierras.js`, y `cortes-elevacion.js`.

| Prueba | Resultado |
|---|---|
| Las cuatro grúas, el brazo, el manipulador y el pórtico | PASS: cogen y posan cubos de 2×2×2 o 3×3×3 (piedra, arena, obsidiana) sin que falte ni sobre un bloque, y un cofre lleno; uno suelto no se lleva el suelo |
| Izar una máquina entera | PASS: la móvil, una perforadora ligera; la de orugas, una aplanadora. Colgada no se puede usar y se posa donde se mira |
| Cabrestante | PASS: saca a otra máquina de un pozo y, atado a un bloque, tira de la propia |
| Plataforma | PASS: sube 8, desde arriba se pica a mano, baja, deja en la azotea de al lado o en el suelo y se para contra un techo |
| Región ajena (`region_grua`) | PASS: ni coge los bloques del vecino ni posa en su terreno, ni a medias |
| `cortes-elevacion.js`: apagar mientras se izan 27 bloques y una máquina | PASS, 5 de 5: siempre 27 bloques y tres máquinas |
| Regresión: `prueba.js`, `accesorios.js`, `brazo.js`, `extras.js`, `cortes.js` (3 de 3) y las máquinas de tierra y transporte | PASS |
| `carga.js` | 20 excavando, 1,91 ms por tick de media (límite: 2 ms) y 5,19 en el percentil 99; 100 aparcados, 0,08 ms |
| Cliente 26.3 | PASS: las ocho; izar 27 ladrillos y una perforadora, plataforma a 8 bloques picando un mineral, torre y pórtico desde la cabina, cable del cabrestante. Capturas `elevacion-*.jpg` |

Fallos que salieron en el cliente, que los bots no notaban, y se arreglaron (los tres primeros tienen ya su comprobación en el guion):

- **Desde la plataforma no se podía picar.** Los ojos quedaban dentro de la caja de clic, y el cliente se la daba a ella. Ahora acaba más abajo.
- **El panel no se abría desde la cabina de la torre.** Medía el alcance desde el pie. A quien va dentro ya no se le mide.
- **Un teletransporte montado en una máquina alta se deshacía.** Al tick siguiente le devolvía al pie. Ahora solo baja a quien sigue allí.
- **La caja de clic de la torre y del pórtico quedaba anclada a la altura del asiento.** El cliente busca las entidades por secciones de 16 bloques,
  según su base, y desde el suelo podía no encontrarla. Ahora hay una de pie en el suelo.
- **La carrocería tapaba lo que se iza.** Las cabinas de grúa llevan cristal hasta abajo por donde se trabaja.
- **La carga en reposo rozaba la pluma.** Ahora cuelga tres bloques más abajo.

Y en el servidor:

- **El gancho ligero cogía obsidiana.** Se comprobaba con la dureza máxima; ahora manda la de su módulo.
- **Mirando un cofre se llevaba también el suelo.** Ahora coge solo bloques iguales al apuntado, o solo cofres.
- **Desde la plataforma se picaba cinco veces más lento**, como en el aire. Compensado mientras se va en ella.

Límites: una máquina colgada se suelta al reiniciar o al descargarse su chunk, y los bloques izados siguen en la grúa. Lo colgado se ve girar con la
grúa, pero se posa alineado con el mundo. Las grúas de pluma necesitan `turret: true`. Al bajar de la plataforma pegado a un techo se puede perder
medio corazón. Sin probar: WorldGuard de verdad, MySQL y dos personas en la misma máquina.

## 0.1.0, transporte: 11 máquinas y 13 módulos (2026-12-26)

Guiones nuevos: `transporte.js`, que carga `tierras.js`, y `cortes-transporte.js`.

| Prueba | Resultado |
|---|---|
| Volcar, con cuatro máquinas | PASS: en el suelo, en un barril y nada en uno con candado; siempre salen las piezas que entraron |
| Camión cisterna | PASS: agua y lava del mundo (la lava no se rellena), vaciar en un depósito de Utilities y recogerlo, 8000 mB antes y después; el motor de combustible quema la lava |
| Remolque, con dos parejas | PASS: engancha, tira, gira detrás, marcha atrás, suelta; por un hueco donde no cabe no pasa ninguno |
| Carretilla y telescópico | PASS: levantan un cofre con lo de dentro y su nombre, lo posan en el suelo y en alto; uno con candado no; de la bodega no se puede sacar |
| Cofres con una región ajena | PASS: ni levanta el del vecino ni posa en su terreno |
| Tren y vagoneta | PASS: curva, cuesta, final de la vía y marcha atrás; la distancia entre los dos, de 3,20 a 3,56 bloques |
| `cortes-transporte.js`: apagar mientras se mueven un cofre lleno y una carga | PASS, 6 de 6: siempre un solo cofre con sus 33 diamantes y 7 tierras; las piedras volcadas nunca aumentan |
| Regresión: `prueba.js`, `accesorios.js`, `brazo.js` y las máquinas sin brazo | PASS |
| `extras.js`, con la región de prueba | 12 de 13; la otra midió 205 RE donde el guion admitía 200, un tick de más de motor. No se repitió tras ampliar el margen |
| `cortes.js` | PASS, 5 de 5: 3360 minerales antes y después |
| `carga.js` | 20 excavando, 1,85 ms por tick de media (límite: 2 ms) y 4,31 en el percentil 99; 100 aparcados, 0,09 ms |
| Cliente 26.3 | PASS: las once, la bodega con páginas, volcar, cofre en las horquillas, remolque y tren. Capturas `transporte-*.jpg`, `volcar-caja.jpg`, `carretilla.jpg`, `remolque.jpg` y `tren.jpg` |

Fallos que salieron y se arreglaron:

- **Dos ids repetidos con Utilities.** `pump` y, de la primera entrega, `compactor`, que choca con Utilities-Machines: no se podrían fabricar ni dar.
  Ahora son `fluid_pump` y `soil_compactor`, y una prueba de Java impide que vuelva a pasar.
- **Marcha atrás el remolque se cerraba en tijera.** Ahora se va enderezando.
- **El brazo telescópico no llegaba a cuatro bloques de alto.** Sale 4,5 en vez de 2,5.
- **El cilindro del mástil tapaba lo que se mira.** Ahora hay uno a cada lado.

Límites: lo que se vuelca en un cofre se pierde si el servidor cae antes de que el mundo se guarde; no se duplica nunca. El cofre que se posa con las
horquillas no tiene ese riesgo. Un remolque se suelta al reiniciar o al descargarse su chunk. Sin ver en el cliente tras el cambio: los cilindros nuevos
del mástil, el marco de las flechas y los avisos al montar.

## 0.1.0, forestal y demolición: 9 máquinas y 13 módulos (2026-12-26)

Guiones nuevos: `forestal.js`, que carga `tierras.js`, y `cortes-forestal.js`.

| Prueba | Resultado |
|---|---|
| Bots en 26.1.2, las nueve | PASS: cada una hace su trabajo. Tala robles, abedules y un abeto gigante de una vez; replanta; tablones; biomasa; volcar troncos en un cofre; obsidiana a diez de alto; ranura de un bloque con los bloques enteros |
| Casa de troncos delante de la taladora | PASS: solo quita lo que toca (12 de 78) |
| Árbol con medio tronco en una región ajena | PASS: de la región no quita nada y lo dice |
| Quedarse sin energía a medio árbol | PASS: al cargarla lo acaba |
| `cortes-forestal.js`: apagar mientras tala | PASS, 4 de 4: 50 troncos antes y después; de 64 brotes se perdieron 2 plantados justo antes del corte, y nunca aparece uno de más |
| Regresión: `prueba.js`, `brazo.js`, `extras.js`, `accesorios.js` y las máquinas sin brazo | PASS |
| Cliente 26.3 | PASS: las nueve y la taladora trabajando. Capturas `forestal-*.jpg` y `talar-*.jpg` |

Fallos que salieron y se arreglaron:

- **El árbol a medias quedaba en el aire.** Al soltar o acabarse la energía olvidaba el árbol; ya sin hojas, no lo reconocía. Ahora lo retoma.
- **Solo talaba si tocaba el tronco.** Con las hojas por delante las iba quitando y se quedaba sin saber que era un árbol. Ahora basta una hoja.
- **La cortadora abría una ranura de dos bloques** al colocarse entre dos columnas. Ahora se coloca centrada en una.
- **Cuatro se calentaban** con lo que traen de serie: autocargador, arrastrador, excavadora forestal y máquina de demolición.

Límites: un árbol que comparte hojas con lo que toca la máquina cae aunque su tronco quede a un lado. Si un árbol entra en una región ajena, se queda
sin talar o a medias. Tope por árbol: 256 troncos y 12 bloques a cada lado.

## 0.1.0, movimiento de tierras: 12 máquinas y 78 módulos (2026-12-26)

Mismo banco. Los guiones nuevos son `tierras.js`, `accesorios.js` y `cortes-tierra.js`.

| Prueba | Resultado |
|---|---|
| `tierras.js`, bots en 26.1.2 | PASS, 56 comprobaciones: las 12 máquinas se colocan, se montan y hacen su trabajo; faros de noche sin dejar rastro; cambio de cabezal, brazo, orugas, motor, batería y nitro |
| `accesorios.js` | PASS, 21 comprobaciones: placa solar, motor diésel, horno, filtro, antorchas, escáner, botón de luces, módulo propio, archivo roto y cambio de velocidad con `reload` |
| `prueba.js`, la Ligera | PASS, 49 comprobaciones |
| `carga.js`: 20 excavando a la vez | 1,80 ms por tick de media, 3,75 en el percentil 99 (límite: 2 ms) |
| `carga.js`: 100 aparcados | 0,08 ms por tick (límite: 0,7 ms) |
| `cortes.js` | PASS, 5 de 5: 3360 minerales antes y después, un solo vehículo y un solo cuerpo; y 2 de 2 al recoger con la versión final |
| `cortes-tierra.js`: apagar mientras se rellena | PASS, 4 de 4: la tierra nunca aumenta; se pierde la puesta desde el último guardado del mundo (de 8 a 30 bloques) |
| `extras.js` con la región de prueba | PASS, 13 comprobaciones: ni pica ni rellena dentro |
| Cliente 26.3 | PASS: las 13 máquinas, panel, 14 ranuras llenas en la excavadora, brazo cavando, luces de noche, nitro (7 b/s), aplanadora y dragalina trabajando. Capturas en `capturas/` |

### Fallos que salieron y se arreglaron

- **La motoniveladora pasaba de largo.** Avanzaba más deprisa de lo que rellenaba y dejaba 15 de 24 huecos. Ahora no avanza mientras le quede un
  hueco delante y lleve con qué taparlo.
- **El brazo podía apuntar al suelo que sostiene la máquina** y se quedaba parado, porque ese bloque no lo quita. Ya no se puede elegir.
- **Un id repetido tumbaba el plugin.** `solar_panel` ya existe en Utilities: el módulo se llama `solar_roof`, y un choque así ahora solo avisa.
- **No se podía montar en las máquinas altas apuntando a la altura normal.** La caja de clic iba montada a la altura del asiento y dejaba hueco debajo:
  0,42 bloques en la Ligera, 1,42 en la excavadora. Ahora otra caja llega hasta el suelo. Solo se vio con el cliente.
- **Lo redondo salía con forma de estrella** en ruedas, ventiladores y rodillos: ahora son octógonos.
- **La excavadora de orugas y la dragalina se calentaban** con lo que traen de serie.

### El brazo, de cuatro formas

Sack pidió cambiar cómo se maneja la excavadora: antes el brazo seguía siempre la mirada y cavaba sin parar.

| Prueba | Resultado |
|---|---|
| `brazo.js`, bot en 26.1.2 | PASS: los cuatro modos desde el panel; mirar no cava; una pulsación, una palada; al soltar para; las palancas no mueven la máquina y el clic no abre el panel; volcar en cofre, suelo y otra máquina; un cofre con candado y un horno no reciben nada; lo que ya se sacó de la bodega no sale otra vez; el modo se guarda |
| `tierras.js`, las seis máquinas con brazo y los cabezales | PASS, 35 comprobaciones |
| `prueba.js` y `tierras.js`, lo que no lleva brazo | PASS, 73 comprobaciones |
| `cortes-volcar.js`: apagar justo al volcar, con el mundo recién guardado | PASS, 2 de 2: lo que sale de la bodega está en el cofre, ni más ni menos |
| Cliente 26.3 | PASS: los cuatro modos, los avisos y el botón del panel. Capturas `brazo-volcar.jpg` y `brazo-palancas.jpg` |

La carga del cucharón está guardada en la bodega hasta que se vuelca: un corte solo olvida que estaba aparte.

### Límites conocidos

- Tras un corte se puede perder tierra recién puesta por la motoniveladora. Nunca aparece de más.
- La luz de los faros solo existe en la pantalla: no evita que salgan monstruos.
- `/rpgvehicles reload` baja a quien esté conduciendo.
- Fabricar una máquina mejor no gasta la anterior.

## 0.1.0, la Perforadora ligera (2026-12-26)

Banco: `E:\Dev\scratchpad\vehiculos-banco` (Docker, jars de desarrollo). Bots en Paper 26.1.2 y cliente Java 26.3 en Paper 26.3-262.

| Prueba | Resultado |
|---|---|
| Pruebas de Java | PASS: Vehicles 24, Utilities 1305, Machines 40, Transport 10. En Vehicles, 36 combinaciones de caída entre el mundo y la base |
| `scripts/prueba.js` | PASS, 41 comprobaciones: colocar, montar, conducir, picar uno a uno, túnel de 2×2, menús, módulos, muelle, recoger, copia del ítem rechazada, cofres, obsidiana, bodega llena, sin energía y muerte del piloto montado |
| `scripts/cortes.js`: `docker kill` en marcha | PASS, 22 de 22 (4 de ellos cambiando módulos): 3360 minerales antes y después, un solo vehículo y un solo cuerpo. Salieron los tres desajustes: mineral perdido que vuelve a la bodega, bloque reaparecido que se vacía y minerales repartidos entre muelle y vehículo |
| `scripts/extras.js`: mesa | PASS: fabrica dos perforadoras, cada una con su identidad, y gasta los ingredientes |
| `scripts/extras.js`: región ajena, con un plugin de prueba que cancela romper y poner | PASS: no se coloca dentro, pica 12 bloques hasta el borde, ninguno de los 1092 de la región, y lo dice |
| `scripts/carga.js`: 20 excavando a la vez | 1,7 ms por tick de media, 3,8 en el percentil 99 (límite del diseño: 2 ms) |
| `scripts/carga.js`: 100 aparcados | 0,07 ms por tick (límite: 0,7 ms) |
| Cliente 26.3 | PASS: ítems, vehículo, montar, conducir, túnel, panel, bodega, módulos, muelle y receta. Capturas en `capturas/` |

### Cambios tras probarla Sack (2026-12-26)

- **«Perforar al empujar» se quitó.** Apagaba el taladro al pasar de 1,5 bloques por segundo, así que al abrirse el túnel se encendía y se
  apagaba y perdía el bloque a medias. Ahora es un interruptor: Espacio o el botón del panel.
- **Nitro**, un módulo nuevo en una cuarta ranura, con Ctrl. Con orugas, 4,5 → 8,1 bloques por segundo y 104 → 1600 RE en el mismo rato.
- `prueba.js`: PASS, 49 comprobaciones (47 en verde y dos fallos del guion en la primera vuelta). `extras.js`: PASS. Pruebas de Java: PASS.
- Sin ver en el cliente: el modelo del nitro montado, sus llamas y el menú de módulos con cuatro ranuras. Los cortes y la carga no se
  repitieron: el guardado y la excavación no cambiaron.

### Fallos que salieron y se arreglaron

- **Un clic del panel contaba dos veces.** El plugin registraba el `GUIListener` que la Lib ya registra. Los botones que alternan se anulaban
  solos y no había aviso. Solo se vio con el cliente; ahora lo comprueba `prueba.js`.
- **El aviso de grietas era la mitad del gasto.** Buscaba jugadores alrededor en cada paso. Ahora va a quien ve el chunk, cada 4 ticks.
- **`/rpgu give` enseñaba la clave** (`material.light_drill.name`) en los ítems de una expansión.

### Sin comprobar

- Un plugin de regiones de verdad (WorldGuard, Lands): se probó con uno propio que cancela los mismos eventos.
- Dos personas a la vez con el mismo vehículo.
- MariaDB o MySQL: todo se hizo con SQLite.

### Trampas

- El mundo del banco se pierde si el contenedor se mata sin pararlo: `banco.sh` hace `docker stop` antes de borrarlo.
- El primer servidor del cliente necesita `public-url` en SackResourcePack y `srp publish`.
- `carga.js` necesita que el bot sea operador; si no, mide cero vehículos.
