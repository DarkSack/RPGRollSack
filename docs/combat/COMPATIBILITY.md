# RPGRoll Combat — compatibilidad

«Probado» quiere decir visto funcionar en un servidor. El 2026-12-04 se probó con bots de mineflayer en un banco (la defensa de la 0.2, el 2026-12-05)
local; el detalle está en [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md).

## Plataforma

| Qué | Estado |
|---|---|
| Paper 26.1.x | Probado en 26.1.2 con bots |
| Paper 26.3 | Arranque, comandos por RCON y cliente real el 2026-12-09 (técnica, esquiva, chakram, tecla Q). Desde ese día el movimiento del brazo se busca por clave: 26.3 lo llama `attack_animation` |
| Java | 25 |
| Folia, Spigot | No |
| Cliente Java | Vanilla, sin mods. Probado con bots en 26.1.2 y con un cliente real en 26.3 (2026-12-23) |
| Bedrock (Geyser) | Aplazado. No se ha mirado ningún control táctil |

## Módulos de RPGRoll

| Módulo | Cómo se conecta | Estado |
|---|---|---|
| Lib | Obligatoria. **Necesita la versión que trae `MeleeHit`** | Probado; también solo con Lib y Combat |
| Items | Marca del ítem, bono de daño proporcional y durabilidad. **La Items nueva necesita la Lib nueva** | Probado: la durabilidad en área. El bono, solo en pruebas automáticas |
| Items: `attack_speed` y `armor_penetration` | Los da por `Stats` (Lib), en %. La penetración ignora además su propia `defense`. **Necesita la Items nueva** | Probado con bots |
| core y Ascension: velocidad de ataque | Se lee el atributo del juego, que ya cambian ellos | Probado con Prisa, Fatiga minera, los rasgos del enano y del gigante y el duelista de Ascension (2026-12-23) |
| Items: escudos y disparador `SHIELD_BLOCK` | Sus escudos pelean como escudo ligero (por material). La guardia de un arma de Combat no lo dispara: vanilla no para nada con ella | Sin probar |
| Extras | Su stamina. Combat le devuelve lo que gastó la pelea (`stamina.yml`, `extras`) | Probado |
| Effects | Sus estados al golpear | Probado (sangrado) |
| Guilds | Aliados, por reflexión | Probado con un team |
| Enchantments, Mobs, Dungeons, Ascension | Sin código propio: ven un golpe vanilla. **Hasta la 1.0.2, pegado a un jefe por partes el golpe se lo llevaba el cuerpo aunque la mira estuviera en una parte** | Probado un jefe de Mobs con modelo (2026-12-24); el resto, sin probar |
| core | Sin código propio. Sus defensas reducen el daño después de la guardia de Combat | Arranca junto a Combat y Magic (2026-12-08); la guardia calcula igual |
| Recipes | Sin código propio: enseña las recetas de mesa y de herrería, que son de Bukkit | Probado: `/recetas mano` con la katana |
| Crafting | Sin código propio. Su «Forja de Hierro» también se abre con una mesa de herrería, pero solo con su estructura; una mesa suelta sigue siendo la del juego | Leído en el código, sin probar |
| SackResourcePack | Sirve los modelos del jar y, desde la 0.6, los fondos de los menús (vistos en un cliente 26.3) | Probado: los 34 están en el zip y se ven en un cliente 26.3 |
| Magic | Sus catalizadores mapeados pelean como báculo; el clic derecho y los hechizos de clic izquierdo al aire siguen siendo de Magic (§8.3 del diseño) | Probado con un bot (2026-12-08): estocada con `fireball` elegido y Embestida Ígnea sin golpe. La técnica del báculo lanza `frost_burst` con `MagicAPI.cast` (cobra su maná y su recarga): probada con un bot (2026-12-08) |

Lib, Items y Combat se publican juntos.

## Otros plugins

| Plugin | Qué se espera | Estado |
|---|---|---|
| WorldGuard | Cancela el golpe vanilla, así que protege igual | Probado con la 7.0.18 (2026-12-23): `pvp` y `damage-animals` paran combo, técnica, chakram y flecha, sin empujón, estados ni maestría |
| GriefPrevention | Lo mismo que WorldGuard | Sin probar |
| FreeMinecraftModels | Esconde la criatura tras su modelo: se le pregunta si lo lleva para poder golpearla. Además vuelve a buscar el objetivo con la mirada y anula el golpe que no le cuadra: Combat le dice que el suyo ya vale (`applyDamage`). **Hasta la 1.0.0 ningún arma de Combat les hacía daño, y en la 1.0.1 fallaban los golpes en salto y parte de los de área** | Probado con la 2.12.3 y jefes de Mobs: suelo, salto y dos a la vez (2026-12-24) |
| MythicMobs | Sus criaturas son entidades normales | Sin probar |
| Citizens | Los NPC se golpean sin mirar PvP ni aliados | Sin probar |
| GrimAC | Los golpes los da el servidor, sin paquetes de alcance. El impulso de algunos ataques y la esquiva usan la velocidad normal de Bukkit | Probado con la 2.3.74 y su configuración de fábrica (2026-12-23): ningún aviso por Combat, con bots en 26.1.2 y con un cliente en 26.3 |
| Otros anticheat | Lo mismo que GrimAC | Sin probar |
| ItemsAdder, Oraxen, Nexo | Sus armas pelean según el material | Sin adaptador propio |
| LuckPerms | Permisos normales | — |
| PlaceholderAPI | Marcadores `%rpgrollcombat_…%` ([FEATURES](FEATURES.md#marcadores)) | Probado con la 2.12.3 |

## Limitaciones conocidas

- **Animación.** Sin mods, el cliente solo sabe mover el brazo: corte o estocada, con duración propia en las
  armas de Combat. Un resource pack no puede cambiar las animaciones del jugador.
- **Ritmo.** Cambia la preparación y la recuperación; el movimiento del brazo dura siempre lo mismo, porque va en el arma.
- **Latencia.** El servidor mira dónde están los objetivos en el tick del impacto. Solo lo suaviza
  `hitbox-margin`.
- **Indicador de ataque.** El del cliente sigue enseñando la recarga vanilla, que Combat no usa.
- **Filo arrasador.** No hace nada con un arma de Combat: el barrido vanilla se sustituye.
- **Lanzas vanilla.** Quedan fuera: atacan por otro camino y Paper no avisa antes.
- **Dragón del End.** Se golpea por partes y lo lleva vanilla.
- **Stamina de Extras.** Si una habilidad te da stamina justo en el golpe, se pierde: Combat repone el valor de
  antes del impacto.
- **Guardia con armas.** Solo las propias de Combat de familias a dos manos. Las de Items y las vanilla bloquean con
  un escudo: ponerles el componente de bloqueo les quitaría el clic derecho.
- **Postura al bloquear.** El cliente 26.1.2 cruza el arma delante en primera persona y levanta el brazo en tercera
  (visto en un cliente 26.3 el 2026-12-23).
- **Modelos.** Necesitan SackResourcePack y que el jugador acepte el pack: quien lo rechace ve un cubo morado. Sin
  SackResourcePack, las armas se ven como su material.
- **Escudo vanilla.** Sigue tardando 0,25 s en bloquear; la ventana de parry empieza cuando ya bloquea.
- **Técnicas.** Van en la tecla de cambiar de mano (F). Con un arma que tiene técnica, F ya no cambia de mano:
  hay que agacharse. Quien tenga otra tecla para cambiar de mano usa la suya.
- **Esquiva.** Con las teclas de fábrica, A, D y S. Quien las cambie esquiva con las suyas: el servidor recibe la
  dirección, no la tecla.
