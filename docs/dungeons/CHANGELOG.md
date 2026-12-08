# RPGRoll-Dungeons — Historial de cambios

Una sección por versión publicada. Cada una dice qué cambia para quien ya tiene mazmorras montadas.

## 1.2.0 (2026-12-08)

Ruinas naturales: estructuras que Minecraft coloca solas al generar el mundo, con guardianes que despiertan cuando
entra un jugador y cofres que no se abren hasta que caen. Trae una, la Cripta olvidada. Necesita RPGRoll-Lib 1.1.14,
RPGRoll-Mobs 1.1.13 y RPGRoll-Guilds 1.1.12, las mismas que la 1.1.12. Probada en Paper 26.1.2 y 26.3.

**Nuevo**

- Carpeta `naturals/`: cada `<id>.yml` es una ruina que apunta a una estructura de `structures/` (NATIVE `.nbt` o
  CUSTOM; una `.schem` no vale, hay que pasarla a `.nbt`). Decide biomas (y con ellos la dimensión), rareza
  (`spacing`, `separation`, `salt`), altura (`placement`), cómo se asienta (`terrain`), estructuras que evitar
  (`avoid`), guardianes (`entity` vanilla o `mob` de RPGRoll-Mobs con `fallback`), `loot-table` y `respawn`. Todos los
  campos, en `naturals/_reference_full.yml`.
- La Cripta olvidada (`naturals/forgotten_crypt.yml`): una sala bajo tierra con tres nichos y un cofre en cada uno, en
  bosques, taiga, llanuras y prados, lejos de aldeas. La guardan 3 esqueletos y 2 zombis.
- Cuando un jugador entra en una ruina (en supervivencia o aventura), aparecen sus guardianes dentro y los cofres
  reciben la tabla de botín, distinta en cada cofre. Mientras vivan, los cofres de la ruina no se abren, no se rompen,
  las tolvas no los vacían y las explosiones no los vuelan. Al morir el último, la ruina queda despejada; con
  `respawn: never` (lo normal) no vuelve a armarse. Si todos se van durante un minuto, los guardianes se retiran y la
  ruina vuelve a dormir sin despejarse.
- `/dungeonadmin natural list`: cada ruina con su estado (activa, pendiente de reinicio o desactivada) y cuántas hay
  despejadas. `/dungeonadmin natural locate <id>`: la más cercana, con un clic para ir (como `/locate`, da `x ~ z`:
  Minecraft no sabe la altura de una estructura sin generar).
- `/dungeonadmin validate` revisa también las ruinas: estructura, biomas, rareza, altura, criaturas, tabla de botín y
  si falta un reinicio. Una ruina con un error bloqueante no se escribe en el datapack; las demás sí.
- `config.yml`: `naturals.enabled: false` apaga todas las ruinas nuevas.
- Las estructuras CUSTOM aceptan estados de bloque en la paleta (`minecraft:chest[facing=east]`), también al pegarlas.

**Al actualizar**

- **Hacen falta dos reinicios.** En el primer arranque, Dungeons escribe un datapack en
  `<mundo principal>/datapacks/rpgroll-dungeons/` y lo avisa en la consola; Minecraft solo lee los datapacks al
  arrancar, así que las ruinas empiezan a salir a partir del segundo. Lo mismo cada vez que cambies algo en `naturals/`
  o en la estructura de una ruina: `/dungeonadmin reload` lo recarga y avisa a los admins de que falta reiniciar.
- **Si no quieres la Cripta**, pon `enabled: false` en `naturals/forgotten_crypt.yml` (o `naturals.enabled: false` en
  `config.yml`) **antes del segundo arranque**. Si ya salió alguna, las que existen se quedan en el mundo, pero no
  despiertan.
- **Solo salen en chunks nuevos.** Lo ya explorado no cambia nunca: para verlas hay que ir a zonas sin generar.
- **No borres la carpeta del datapack** a mano: los chunks que ya tienen una ruina darán avisos de «estructura
  desconocida» en la consola al cargarse. Para dejar de generarlas, usa `enabled: false`.
- Las criptas buscan un sitio llano, pero en una ladera empinada la salida de la escalera puede quedar bajo tierra.
- Los textos nuevos salen del jar aunque tengas tu propia carpeta `lang/`. La línea de `natural` en la ayuda de
  `/dungeonadmin` y el recuento de ruinas en el mensaje de `reload` no aparecen hasta que los añadas a tu
  `lang/<idioma>.yml` (o borres el archivo para que se cree de nuevo).

## 1.1.12 (2026-12-05)

Versión de corrección. Arregla lo que la 1.1.11 anunciaba y no hacía; el detalle de cada fallo (D01–D24) está en
`docs/superpowers/specs/2026-12-03-dungeons-auditoria.md`. Necesita RPGRoll-Lib 1.1.14, RPGRoll-Mobs 1.1.13 y
RPGRoll-Guilds 1.1.12, las mismas que la 1.1.11.

**Lo que estaba roto**

- Un jefe que no existe (id mal escrito o pack sin instalar) daba la sala por superada al entrar; si era la última, el
  grupo cobraba sin pelear. Una oleada sin ninguna criatura válida no terminaba nunca. Ahora esas mazmorras no dejan
  entrar, y si una falla a mitad de corrida se cierra sin botín y sin contar como derrota.
- Al apagar el servidor las corridas no se cerraban: los jugadores quedaban dentro y las criaturas no se retiraban. Ahora
  se cierran, y quien estaba dentro vuelve a su punto de partida al conectarse otra vez.
- Sin Vault, una recompensa de dinero dejaba al grupo encerrado en la última sala. Ahora el dinero se paga si hay
  economía, y si una recompensa falla el resto se reparte igual.
- Las mazmorras de los packs Reino No-Muerto, Mareas Malditas y Dinastía de Jade escribían `rewards:` y no pagaban nada.
  Ahora `rewards:` se lee igual que `loot:`, y los packs traen el botín corregido.
- Quien caía y reaparecía en su casa seguía bajo las reglas de la mazmorra (sin curarse, gastando vidas del grupo).
- Las flechas y demás proyectiles no llevaban el daño de la dificultad ni contaban como contribución.
- Matar al jefe en una sala con oleadas descontaba una criatura de la oleada y no lanzaba `BOSS_DEFEATED`.
- Todas las criaturas salían en el punto de entrada, encima de los jugadores. Ahora se reparten por la sala.
- Las criaturas de la acción `SPAWN_MOB` no se seguían ni se limpiaban con la corrida.
- `/dungeonadmin reload` no releía `config.yml`.
- La mazmorra de referencia usaba `%player%` en una recompensa `COMMAND`, que el motor no cambia. Ahora usa
  `{player}`, el único que se sustituye.

**Opciones que no hacían nada y ahora sí**

- `loot-multiplier` de la dificultad.
- Los modificadores `DOUBLE_DAMAGE_TAKEN`, `CONSTANT_RAIN` (llueve solo para el grupo) y `REDUCED_TIME_LIMIT`.
- `delay-before` de las oleadas y su límite de tiempo.
- `seconds` en los objetivos `SURVIVE_TIME` y `RESIST_TIME` (antes contaba `amount`: «sobrevive 30 segundos» se cumplía
  en uno).
- `mechanism-id` de `ACTIVATE_MECHANISM`: sin coordenadas solo cuentan los bloques que se accionan (palancas, botones,
  placas…), no cualquier clic.
- `bounds`: quien sale de los límites vuelve a la entrada de su sala.

**Cambios de comportamiento**

- Dentro de una corrida no se rompen ni colocan bloques, salvo los que pida un objetivo (`DESTROY_BLOCK`,
  `COLLECT_ITEM`). En creativo no se aplica. Se apaga con `protect-blocks: false` en `config.yml`.
- `bounds` solo se aplica si todas las salas caen dentro; si no, `/dungeonadmin validate` lo avisa.
- `/dungeon leave` saca solo a quien lo escribe; antes terminaba la corrida de todo el grupo.
- `/dungeon revive` solo funciona con los modos `BY_TEAMMATE` y `WITH_ITEM` (que gasta el ítem), y nadie puede
  revivirse a sí mismo. `AUTO` revive al momento y `AFTER_TIMER` al acabar su tiempo. Sin `revive:` en el YAML, el modo
  es `NONE`.
- Las salas sin oleadas, jefe ni objetivos ya no se saltan en el mismo tick: duran 5 s la entrada, 10 s historia y
  cinemática, y 20 s descanso y tesoro.

**Nuevo**

- `/dungeonadmin validate [id]`: lista lo que falla en cada mazmorra (jefes o criaturas que no existen, mundos sin
  cargar, salas fuera de los límites, recompensas o ítems de revivir que no existen, salas repetidas, acciones
  desconocidas). Distingue lo que impide jugarla de los avisos.

**Al actualizar**

- Basta con cambiar el jar. Los mensajes nuevos salen del jar aunque tengas tu propia carpeta `lang/`, pero los que
  cambiaron no: la ayuda de `/dungeonadmin` no mostrará `validate` hasta que añadas la línea a tu `lang/<idioma>.yml` (o
  borres el archivo para que se cree de nuevo).
- `config.yml` no se reescribe: `protect-blocks` vale `true` aunque no aparezca.
- Pasa `/dungeonadmin validate` tras actualizar. Las mazmorras que señale como «no se puede jugar» ya no dejan entrar.
