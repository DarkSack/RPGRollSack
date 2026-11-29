# QA de RPGRoll-Traps 1.2.0 en banco (2026-11-29)

## Montaje

- Banco Docker `structures-qa`, en `E:\Dev\scratchpad\structures-20261123`, con Paper 26.1.2.
- Plugins:
  - RPGRoll-Lib 1.1.14;
  - jars de desarrollo Traps 1.2.0 y Guilds 1.1.12 (`-Prpgroll.dev=true`, compilados con permiso de Sack);
  - GriefPrevention 16.18.7.
- Bots con mineflayer y RCON. Guiones en `E:\Dev\scratchpad\traps-qa-20261129` (`qa.js`, `reinicio.js` y `perf.js`); resultados brutos en `resultados.txt`.
- Personajes:
  - `Dueno`, dueño de las trampas;
  - `Aliado`, en su equipo (`/team invite` y `/team accept`);
  - `Intruso`;
  - `Limite`.
  - Ninguno es op.
- Ajustes del banco (no son del plugin) en GriefPrevention y Paper:
  - `LoginCooldownSeconds 0`;
  - `ProtectFreshSpawns false`;
  - `MaxPlayersPerIpAddress 50`;
  - `BlockSurfaceOtherExplosions false`, para poder probar la TNT;
  - `connection-throttle -1`.

## Resultado: todo PASS

| Prueba | Resultado |
|---|---|
| `/trapadmin give` | Llega el ítem con nombre, lore, `item_model` y datos de trampa. |
| Colocar como jugador | Queda en `locations.yml` al momento y con `owner`. El bloque es el del YAML y el detalle 3D queda encima. Se avisa al jugador. |
| Colocar en el mismo bloque | Se rechaza. |
| Pisar el cepo | Dueño: sin daño. Aliado: sin daño. Intruso con PvP: −6 de vida, lentitud y gasta una carga (3 a 2). |
| PvP apagado (`gamerule pvp false`) | El intruso no recibe daño, pero la trampa se dispara y gasta una carga (2 a 1). La alarma avisa al dueño y hace brillar al intruso. |
| Camuflaje | Mayús + tablones de roble: se rechaza (inflamable). Mayús + bloque de diamante: cambia el bloque, se guarda `camouflage`, gasta un bloque y el detalle sigue encima. |
| El intruso rompe una trampa camuflada | Salta (−6), se quita del registro, no suelta nada y el detalle desaparece. |
| El dueño recoge la suya | Recupera el ítem de la trampa. |
| TNT al lado de una mina | El bloque de control explota y la mina sigue (bloque y registro). |
| Límite de 8 | Se colocan 8 de 9. Sale el aviso «Ya tienes 8 trampas colocadas…» y el ítem rechazado no se pierde. |
| Zona de GriefPrevention del dueño | El intruso no puede colocar («You don't have Dueno's permission to build here.») y conserva el ítem. |
| Pinchos con zombi encima | Hierro: muere sin experiencia. Oro: muere y suelta experiencia. Diamante con el dueño conectado: muere y suelta experiencia. Diamante con el dueño desconectado: igual que el oro. |
| Pinchos con jugadores | El aliado no recibe daño. El intruso con PvP pierde ~3,7 de vida por segundo. |
| Respiradero de llamas | Quema a un zombi (`Fire` 35 s). Es el arreglo de la revisión final, probado en el juego. |
| Detalle 3D | Visible en las 8 trampas de jugador: cepo, alarma, mina, respiradero, runa, bobina y pinchos de hierro y de oro. |
| Reinicio (`docker restart -t 60`) | Las mismas 8 trampas siguen con su tipo. El cepo disparado justo antes conserva sus 2 cargas y vuelve a ARMED. Los 8 detalles reaparecen. |

## Rendimiento

Condiciones: 2 jugadores caminando y 10 zombis sueltos por la zona, durante 75 s. Cifras de `/mspt` (media de 5 s / media de 1 min).

| Caso | 1.ª pasada | 2.ª pasada |
|---|---|---|
| Sin trampas | 3,1 / 3,7 ms | 3,9 / 4,1 ms |
| Con 480 trampas de jugador (pinchos de hierro, runas, alarmas y cepos), cada 4 bloques en 100×80 | 4,1 / 4,8 ms | 4,3 / 4,4 ms |

Coste: unos +0,7 ms por tick de media. Cumple la meta (500 trampas, ≤1 ms).

Nota: de las 500 entradas generadas a mano cargaron 480. Las que no cargaron tenían claves como `100000e0` sin comillas, que YAML lee como un número con exponente. Es un fallo del generador. El plugin guarda con `config.save`, que pone comillas a esas claves.

## Hallazgos del banco (fuera del alcance de 1.2.0, ya estaban antes)

- El radio de las trampas de punto se mide desde la esquina del bloque, no desde su centro. Una alarma de radio 2,5 no ve a quien está a 2,0 del centro por el lado +Z.
- El aviso del log dice «aplica con /srp rebuild». En main hay un cambio sin commit de otra sesión que lo pasa a `/srp publish`.

## Sin probar en el banco

- Cómo se ve el detalle 3D en el cliente real de Sack, y si asoma lo justo.
- Pistones.
- Guilds con gremio. Se probó el equipo (`/team`); `Allies` usa el mismo camino para equipo y gremio.
- Rayo, congelación y poción de la runa y de la bobina: solo se comprobó que se colocan y que se ve el detalle.
