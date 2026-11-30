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

## Segunda tanda (2026-11-30, `qa2.js`): 22/22 PASS

- **Gremio** (`/guild create`, invitación desde el menú de miembros, `/guild accept`): el compañero de gremio, sin estar en el mismo equipo, no se hiere en el cepo. Un intruso sí (20→14).
- **Pistones**: ni un pistón normal empujando ni uno pegajoso recogiéndose mueven los pinchos, y la trampa sigue registrada.
- **Bobina Tesla**: cae un rayo (solo efecto) sobre el intruso, que pierde 5 de vida; el rayo no prende fuego y el compañero no recibe nada.
- **Runa de escarcha**: congela al intruso (`TicksFrozen` 148) y le pone lentitud; al compañero no.
- **Torreta alquimista**: se carga con el **Frasco alquímico** nuevo (`ammo/alchemist_flask.yml`) desde su menú. El intruso queda con Lentitud II y Debilidad, sin perder vida, y el compañero no recibe nada.

Fallo encontrado y arreglado: cada munición trae su propio impacto, que manda sobre el de la torreta. Como ninguna de las cuatro tenía el impacto de la alquimista, esta solo podía disparar virotes o curar, nunca sus pociones. El frasco alquímico usa el modelo del proyectil `projectile/flask`, que ya tenía mapeo para Bedrock.

Trampa del banco: `data get ... active_effects` por RCON corta la lista con «...». Para comprobar un efecto hay que preguntar por él: `active_effects[{id:"minecraft:slowness"}]`.

## Cliente real (2026-11-29)

Visto en el cliente de Sack: el detalle 3D asoma lo justo, el lore está en español y las líneas largas se parten en líneas parejas.

## 1.2.1 (2026-11-30, cliente real)

- **1.2.0 en main** (mundo `creativo`): pack nuevo, los 9 iconos, cuatro textos, colocar las 9 trampas y recoger el cepo: bien.
- **1.2.0 en el banco**: pinchos de oro y diamante (matan al husk y dan experiencia), camuflaje y frasco en la torreta: bien. Cuatro fallos (tres de Traps y uno de Structures).
- **1.2.1 en el banco** (jar de desarrollo):
  - El frasco y la carga incendiaria, usados con clic derecho, no se gastan, no se ven vacíos en el cliente y no encienden fuego.
  - El frasco ya no dice «Sin efectos». Con el frasco en la mano, el clic en la torreta abre su menú; cargado, lo dispara (Debilidad, sin daño).
  - El camuflaje dice «Trampa camuflada con Bloque de diamante» y la ayuda de `/trapadmin` lista `give`.
- El icono del frasco es `FERMENTED_SPIDER_EYE`: `DRAGON_BREATH` daba el progreso de vanilla «¡Qué mal aliento!» y `SPLASH_POTION` se lanzaba.
- **1.2.1 en main con el cliente** (jar de venta, `creativo` en supervivencia y pacífico):
  - Dos clics derechos al suelo con el frasco y dos con el virote incendiario: no se gastan (3 y 3 en pantalla y en el servidor) y no hay fuego. La descripción no dice «Sin efectos».
  - Torreta alquimista: el clic con un frasco en la mano abre el menú. Con «mobs pasivos» activado gastó los 3 frascos y le puso Debilidad y Lentitud II a una vaca, sin daño. No disparó a su dueño. Rota a mano, quita su bloque y devuelve solo su ítem (probada sin munición dentro).
  - Cepo: colocar, camuflar («Trampa camuflada con Bloque de diamante») y recoger, que devuelve la trampa y el bloque. `/trapadmin` en el juego lista `give`.
  - Los frascos ahora se apilan: `stack-size` solo cambia el texto de la descripción.
- **1.2.2**: `/trapadmin turret remove` dejaba en el mundo el bloque base de la torreta y perdía la munición cargada. También perdía los cambios del cofre de munición si alguien lo tenía abierto. Pasaba con todas las torretas con bloque base, no solo con las de jugadores, porque es el motor quien pone ese bloque. Ahora el comando y romper la torreta comparten la misma baja (`TurretRemover`): cierra el cofre y suelta la munición. El comando quita además el bloque, solo si sigue siendo el de la torreta, y no devuelve el ítem. 164 pruebas de Traps, 6 nuevas en `TurretRemoverTest` (no cubren un cofre abierto).
- **1.2.2 en el servidor de pruebas (2026-11-30, bots, jar de desarrollo)**: `qa3.js`, 33 comprobaciones en verde.
  - `turret remove`, torreta de jugador con 70 virotes y de comando con 30: quita el bloque, suelta toda la munición (64+6 y 30) y no queda modelo ni registro.
  - Con el cofre abierto (10 guardados y 5 sin guardar): se cierra y se recuperan los 15.
  - Romper a mano una torreta con 70 virotes: devuelve los 70 y un solo ítem de torreta.
  - Si el bloque es otro (piedra), se queda. Solo se puede probar cambiándolo justo antes de `remove`, porque el motor repone el bloque base. Con un id que no existe, avisa y no quita nada.
  - Las 33 salen de dos pasadas: la completa se colgó en el caso de la piedra por el guion (dos comandos RCON a la vez). Se corrigió y se repitieron ese caso y el del id. En la primera de todas, los 10 FAIL también eran del guion: RCON corta los datos largos, el bot cuenta mal el inventario con el cofre abierto y la piedra ya se había repuesto.
  - Control con la 1.2.1 de desarrollo: los tres casos de `remove` fallan; dejan el bloque, pierden los 70, 30 y 15 virotes y el cofre sigue abierto.
  - Sin errores de Traps en la consola con la 1.2.2.
- **1.2.2 con el cliente real (2026-11-30, servidor de pruebas, jar de desarrollo)**: las seis torretas incluidas, colocadas a mano y quitadas con `turret remove` por consola. En todas desaparecen el bloque y el modelo, y no queda registro.
  - Vigilancia, con el cofre abierto y 20 virotes sin guardar: el cofre se cierra solo y caen los 20.
  - Sanación, con el cofre abierto, 4 ampollas dentro y 6 en el cursor: las 6 vuelven al inventario y las 4 caen al suelo.
  - Alquimista (2 frascos) y warden (5 cargas), con el cofre cerrado: se recupera todo. Los frascos se apilan desde la 1.2.1.
  - Cámara, mientras se mira por ella: se vuelve al sitio y a supervivencia, y no queda barrera. Monitor: tampoco queda barrera.
  - Sin errores de Traps en la consola. No se probó a ejecutar `turret remove` desde el chat del cliente, ni a romper a mano una torreta cargada (eso solo con bots).
