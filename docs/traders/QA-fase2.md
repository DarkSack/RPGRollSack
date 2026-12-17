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

1. **MySQL/MariaDB cortado en marcha (pendiente).** El servidor no se congela y el historial avisa, pero se puede seguir
   comerciando sin que se guarden el diario, los usos ni el buzón: un envío de buzón en ese rato se perdería. Además no
   reconecta: hay que reiniciar el servidor. Con SQLite no aplica.
2. **RPGRoll-NPCs sin RPGRoll-Quests (fallo de NPCs, pendiente).** Al pulsar un NPC salta `NoClassDefFoundError:
   NpcTalkEvent` y no se ejecutan sus acciones. `QuestsIntegration.isAvailable()` está en la misma clase que usa el evento
   y la JVM lo carga al verificarla. Visto en 1.1.8; el código de 1.1.9 es el mismo. El banco llevó Quests para seguir.
3. `audit` responde un instante después: en el juego se ve, pero por RCON la respuesta llega vacía.

## Sin probar

Un cliente real de Java, Bedrock, y la reposición por tiempo con el reloj real (solo en pruebas unitarias).
