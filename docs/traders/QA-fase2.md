# QA de RPGRoll-Traders 0.1.0, fase 2 (comercio)

2026-12-17. Jar de desarrollo del commit 5046bf57. Paper 26.1.2 (build 74), RPGRoll-Lib 1.1.14, VaultUnlocked 2.20.3,
RPGRoll-NPCs 1.1.8 y RPGRoll-Quests 1.1.8, con bots (sin cliente real). Banco en `E:\Dev\scratchpad\traders-qa`,
contenedores `traders-qa` y `traders-qa-maria`, guion `scripts\qa.js`.

Tres pasadas: Vault con un proveedor de prueba y SQLite; RPGRoll-Economy 1.1.10 y SQLite; RPGRoll-Economy y MariaDB 11.8
(esta, sin los pasos de precio 0 y NPC).

| Qué | Vault | Economy | MariaDB |
|---|---|---|---|
| cave_goblin cinco veces; la sexta sale agotada; usos por jugador | bien | bien | bien |
| Pedir 8 con 5 en stock hace 5 y para | bien | bien | bien |
| blacksmith cobra dinero e ítems; sin dinero no quita nada; farmer paga | bien | bien | bien |
| Economía caída en caliente al comprar y al vender: lo dice y no mueve nada; al volver funciona | bien | bien | bien |
| Precio 0 no cobra; `price.base` negativo se rechaza con aviso | bien | bien | — |
| Inventario lleno: no quita nada | bien | bien | bien |
| Solo el clic izquierdo confirma; dos clics seguidos al confirmar hacen un intercambio | bien | bien | bien |
| NPC con `COMMAND: rpgtraders open cave_goblin {player}` | bien | bien | — |
| `docker kill` y arranque: usos iguales; el intercambio a medias se entrega una vez | bien | bien | bien |
| Buzón: salir antes de la entrega no pierde nada; lleno avisa; triple clic en «Recoger» no duplica | bien | bien | bien |
| Historial y `audit` | bien | bien | bien |

El intercambio a medias y los envíos del buzón se metieron en la base con el servidor parado.

## Hallazgos

1. **MySQL/MariaDB cortado en marcha (arreglado).** Se podía seguir comerciando sin guardar el diario, los usos ni el
   buzón, y no reconectaba. Ahora lo escrito espera en memoria y en orden, no se comercia mientras la base no responda, y
   reconecta sola (cada 30 s como mucho). Probado parando MariaDB: el intercambio hecho justo antes de notar la caída se
   guardó al volver, con sus usos; después se comerció sin reiniciar. El aviso del historial puede tardar hasta 5 s con
   la base caída. Si el servidor se apaga o se cae antes de que vuelva la base, lo que esperaba se pierde (al apagar lo
   dice en la consola).
2. **RPGRoll-NPCs sin RPGRoll-Quests (arreglado en NPCs 1.1.10, rama `npcs-1110`, sin publicar).** Al pulsar un NPC saltaba
   `NoClassDefFoundError: NpcTalkEvent` y no se ejecutaban sus acciones: la JVM carga el evento al verificar
   `QuestsIntegration`, que también tenía la comprobación. Probado en el banco sin Quests. Las clases de integración de
   los demás módulos cargan bien sin el otro plugin.
3. `audit` responde un instante después: en el juego se ve, pero por RCON la respuesta llega vacía.

Segunda pasada tras los arreglos, con Economy, MariaDB y NPCs 1.1.10 sin Quests: todo bien.

## Sin probar

Un cliente real de Java, Bedrock, y la reposición por tiempo con el reloj real (solo en pruebas unitarias).
