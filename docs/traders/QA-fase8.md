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
