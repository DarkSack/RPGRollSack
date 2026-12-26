# RPGRoll-Vehicles — Pruebas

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
