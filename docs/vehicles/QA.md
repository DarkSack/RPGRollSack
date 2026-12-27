# RPGRoll-Vehicles — Pruebas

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
