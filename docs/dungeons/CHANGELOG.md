# RPGRoll-Dungeons — Historial de cambios

Una sección por versión publicada. Cada una dice qué cambia para quien ya tiene mazmorras montadas.

## 1.4.2 (2026-12-23)

Las criaturas pelean dentro de su sala. Necesita lo mismo que la 1.4.1. Lo marcado con (Mobs) pide además RPGRoll-Mobs
1.10.0; con una anterior, Dungeons funciona igual que antes en eso.

- (Mobs) Las criaturas de una corrida saben dónde está cada vivo del grupo, aunque haya un muro, y no hacen caso de nadie más.
- (Mobs) Los guardianes de una ruina natural la defienden y se vuelven si los alejas.
- Una criatura que se sale de los `bounds` vuelve cerca de la entrada de su sala.
- Arreglado: el juego podía borrar a una criatura lejos de los jugadores, y la oleada no terminaba nunca.
- El jefe de ejemplo de `goblin_den`, `ash_colossus`, avisa antes de golpear (viene en RPGRoll-Mobs 1.10.0).

## 1.4.1 (2026-12-21)

Los menús ya no salen rotos a quien no tiene el paquete de recursos. Necesita RPGRoll-Lib 1.1.16: actualízala antes; con
una más vieja Dungeons se desactiva y la consola lo dice. RPGRoll-Mobs 1.1.13 y RPGRoll-Guilds 1.1.12 siguen valiendo.

- Con `menus.pack: auto`, los menús dibujados solo los ve quien tiene cargado el paquete con esos fondos. Los demás
  (quien lo rechaza, o todos hasta el primer `/srp publish`) ven menús de cofre. En la 1.4.0 veían «▯» en el título y
  cuadros morados.
- Un prefijo escrito a mano en `menus.pack` se dibuja siempre, como antes.

## 1.4.0 (2026-12-21)

Menús dibujados y un editor que ya no pierde cambios. Necesita lo mismo que la 1.3.3: RPGRoll-Lib 1.1.14, RPGRoll-Mobs
1.1.13 y RPGRoll-Guilds 1.1.12.

**Al actualizar: si tienes SackResourcePack, ejecuta `/srp publish` después de reiniciar.** Hasta que los jugadores reciban
el paquete nuevo verán mal los títulos y no verán algunos botones. Sin SackResourcePack no hay que hacer nada: los menús
siguen siendo de cofre.

**Menús dibujados**

- Los 18 menús (navegador, entrada, biblioteca de estructuras y todo el editor) tienen su fondo y sus botones. El arte va
  en el jar y se registra solo en SackResourcePack.
- `menus.pack` en `config.yml`: `auto` (de serie, también en los servidores que ya existen), `""` para dejar los menús de
  cofre, o el prefijo de otro paquete.

**Arreglos del editor**

- Guardar una mazmorra instanciada le quitaba `mode`, `template`, `time-limit` y `max-instances`, y pasaba a ser de sitio
  fijo. **Si editaste alguna instanciada con una versión anterior, revisa su YAML.**
- Guarda sobre el archivo del que se cargó la mazmorra. Antes escribía siempre en `dungeons/<categoría>/<id>.yml` y dejaba
  dos con el mismo id. Si ya tienes repetidos, la consola avisa al arrancar («duplicado») y el editor escribe en el que se
  carga: borra tú el que sobre. Los comentarios del archivo se pierden al guardar.
- Al escribir un dato en el chat, el menú vuelve a abrirse, también con «cancelar». Antes no volvía y se perdía todo lo
  editado sin guardar.
- El navegador y las listas usan lo recién guardado. Antes seguían con la versión vieja hasta recargar, y volver a editar
  desde el navegador borraba los cambios anteriores.
- `/dungeonadmin reload` lee el archivo aunque la mazmorra se haya editado antes con el editor. Antes, un cambio hecho a
  mano no se notaba hasta reiniciar.
- «Eventos» se abre en una sala que aún no tiene ninguno.

## 1.3.3 (2026-12-16)

**Respiro tras caer el grupo**

- Al caer el grupo entero, la sala tarda 5 segundos en volver a empezar: el grupo espera en la entrada con la cuenta
  atrás en pantalla, sin criaturas, sin acciones `ROOM_ENTER` y sin que cuenten los tiempos de la sala. Antes empezaba al
  momento, con los enemigos encima. El `time-limit` de una instanciada sí sigue corriendo.
- Se ajusta en cada mazmorra con `checkpoints.retry-delay` (o en el editor, en Checkpoints/Revivir). **Las que no lo
  escriben pasan a esperar 5 s**; con `retry-delay: 0s` vuelve a ser como antes.

**Guardianes de las ruinas**

- Ya no arden al sol: subían por la escalera y la ruina se iba despejando sola. Para que ardan, `burns-in-day: true` en
  esa entrada de `guardians`.
- Un zombi que cae al agua ya no pasa a ahogado. La ruina lo perdía de vista: quedaba suelto y no hacía falta matarlo
  para abrir los cofres. Los que ya quedaron sueltos siguen en el mundo: hay que matarlos a mano.
- Ya no se hacen daño entre ellos.

**Salas que no acababan**

- Un zombi de una oleada que se ahogaba pasaba a ser otra criatura, su muerte no contaba y el grupo se quedaba encerrado.
  Las criaturas de una corrida ya no se transforman (los slimes sí se dividen; sus trozos no hace falta matarlos).

## 1.3.2 (2026-12-16)

- Arreglado: al cargar zonas lejanas salía `ConcurrentModificationException` en consola (`Could not pass event
  ChunkLoadEvent to RPGRoll-Dungeons`). Ese chunk se quedaba sin revisar, y una ruina ya despierta podía tener ahí
  cofres sin botín y sin bloquear hasta su siguiente despertar. No hay que tocar nada: lo pendiente se revisa solo.

## 1.3.1 (2026-12-12)

Arregla la pantalla de muerte de una corrida y avisa de Multiverse-Inventories, las dos cosas vistas al probar la
1.3.0 con un cliente real. Mismos requisitos que la 1.3.0: RPGRoll-Lib 1.1.14, RPGRoll-Mobs 1.1.13 y RPGRoll-Guilds
1.1.12. El arreglo está probado con un cliente real en Paper 26.3.

**Arreglos**

- **Pantalla de muerte bloqueada.** Cuando caía el grupo entero (o el único jugador), la pantalla de muerte se quedaba
  con «Reaparecer» en gris y solo se salía desconectando. Pasaba en todas las mazmorras, también en las de sitio fijo
  y en versiones anteriores: el grupo reaparecía y se curaba antes de que la muerte terminara, y el servidor ya no
  aceptaba el botón. Ahora la muerte se cuenta un instante después y el grupo vuelve a la sala del checkpoint.

**Al actualizar**

- **Si usas Multiverse-Inventories** (u otro plugin que separe el inventario por mundo), añade el mundo de instancias
  al grupo de tu mundo de juego: `/mvinv add-worlds default rpgroll_instances` (cambia `default` por tu grupo). Si
  no, dentro de una mazmorra instanciada los jugadores no llevan su inventario, y la experiencia del premio se queda
  en ese mundo.

## 1.3.0 (2026-12-12)

Instancias: una mazmorra con `mode: instanced` se juega en una copia propia para cada grupo, en un mundo vacío
aparte, así que varios grupos juegan la misma mazmorra a la vez. Además, quien se desconecta ya no pierde la corrida.
Necesita RPGRoll-Lib 1.1.14, RPGRoll-Mobs 1.1.13 y RPGRoll-Guilds 1.1.12, las mismas que la 1.2.0. No necesita
WorldEdit ni RPGRoll Structures. Probada en Paper 26.1.2 con jugadores y en 26.3 sin ellos (mundo, captura, pegado y
caída del servidor).

**Nuevo**

- `mode: instanced` en el YAML de una mazmorra. Cada grupo juega en su parcela del mundo de instancias
  (`rpgroll_instances`), construida desde la plantilla de la mazmorra: `instances/templates/<id>.nbt`, o el archivo que
  diga `template:`. Las coordenadas de salas, mecanismos y jefes se siguen escribiendo en la construcción original;
  la esquina mínima de `bounds` es el origen de la plantilla. Sin `mode`, la mazmorra sigue de sitio fijo, como hasta
  ahora.
- `instances.yml`: nombre del mundo, distancia entre parcelas, corridas a la vez en todo el servidor (8), bloques por
  tick al construir (20 000), plazo para volver tras desconectarse (300 s), plazo para retomar (30 min) y
  `keep-inventory`. Por mazmorra: `max-instances` y `time-limit`.
- Al entrar, el grupo ve «Preparando la mazmorra» en una barra mientras se construye su parcela, y después aparece en
  la primera sala. Si no quedan parcelas, hace cola como antes. Al terminar, cada uno vuelve a donde estaba y la
  parcela se limpia para el siguiente grupo.
- **Reconexión, en todas las mazmorras.** Quien se desconecta conserva su sitio durante `reconnect-seconds` y vuelve
  a la sala en la que va el grupo. Mientras falta, no cuenta para la derrota del grupo.
- **Retomar tras un reinicio o una caída (instanciadas).** Si el servidor se apaga o se cae con un grupo dentro, o si
  se va todo el grupo, la corrida queda en pausa. Cuando vuelve un miembro antes de `resume-minutes`, se reconstruye
  la parcela y la corrida sigue en la sala del último checkpoint. Pasado el plazo, se da por abandonada, sin
  recompensa.
- `time-limit`: la corrida acaba en derrota al vencer, con el tiempo restante en una barra. No corre mientras la
  corrida está en pausa ni se reinicia con `/dungeon restart`.
- `/dungeon restart`: el líder reconstruye la parcela y vuelve a empezar desde la primera sala, sin gastar
  reintentos. Solo en instanciadas.
- `/dungeonadmin instance capture <id>`: guarda la región `bounds` de la construcción en una plantilla `.nbt`, con
  cofres y decoración. Pide `confirm` porque el servidor puede trabarse un momento. `instance list` muestra las
  parcelas y quién las usa; `instance reset <id-de-corrida|mazmorra|all>` cierra corridas y devuelve a los jugadores.
- Portales: `/dungeonadmin portal wand` da la vara para marcar dos esquinas, y `portal set <id> <mazmorra>` guarda la
  región. Al pisarla, el líder ve el menú de entrada (dificultad y entrar); los demás, a quién esperar. `portal remove`
  y `portal list` para gestionarlos.
- NPC: `/dungeonadmin npc create <mazmorra>` pone un maniquí que abre el mismo menú con clic derecho; `npc remove`
  quita el que estás mirando. Portales y NPC valen también para mazmorras de sitio fijo.
- `/rpgdungeons`, otro nombre de `/dungeon`.
- `/dungeonadmin validate` revisa las instanciadas: sin `bounds`, sin plantilla, plantilla de otro tamaño que
  `bounds`, plantilla que no cabe en la parcela y salas fuera de `bounds`. Con un problema grave no se puede entrar.
- Pegar una estructura con `/dungeonadmin structure paste` (NATIVE y CUSTOM) ya no escribe todo en un tick: va por
  tandas, como las parcelas. Siguen de golpe una NATIVE con espejo y las `.schem` (WorldEdit reparte las suyas).
- `trial_of_ash` pasa a instanciada, con su plantilla, 15 minutos de límite y 3 corridas a la vez.

**Al actualizar**

- **Tus mazmorras siguen de sitio fijo.** Lo único que cambia sin pedirlo es la reconexión: quien se desconecta ya
  no sale al momento, sino a los 5 minutos (`reconnect-seconds` en `instances.yml`). En una mazmorra de sitio fijo,
  si se desconecta todo el grupo, el sitio queda ocupado hasta que vence ese plazo.
- **`trial_of_ash` se actualiza sola a instanciada si nunca editaste su YAML**, y entonces se crea el mundo
  `rpgroll_instances` al arrancar (solo se crea si alguna mazmorra está instanciada). Si no lo quieres, cambia
  cualquier cosa en `dungeons/trial_of_ash.yml` antes de poner el jar nuevo (una línea de comentario basta): un
  archivo editado no se toca, y la versión nueva queda en `.rpgroll/actualizaciones/` para comparar.
- **Pasar una mazmorra tuya a instanciada:**
  1. Comprueba que su `bounds` abarca toda la construcción.
  2. `/dungeonadmin instance capture <id>` y después `confirm`.
  3. Pon `mode: instanced` en su YAML y `/dungeonadmin reload`.
  4. `/dungeonadmin validate <id>`.
  Si es la primera instanciada, reinicia el servidor para que se cree el mundo de instancias.
- El mundo de instancias no es para jugar fuera de una corrida: quien entra sin corrida (por `/tp`, una cama o un
  portal) vuelve fuera, salvo con `rpgrolldungeons.admin.*`. Con `keep-inventory: true` (lo normal), morir allí no
  suelta nada.
- Los textos nuevos salen del jar aunque tengas tu propia carpeta `lang/`. Las líneas de `instance`, `portal` y `npc`
  en la ayuda de `/dungeonadmin` no aparecen hasta que las añadas a tu `lang/<idioma>.yml` (o borres el archivo para
  que se cree de nuevo).
- Sin probar con un cliente Bedrock: los menús nuevos son de inventario, como los de antes.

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
