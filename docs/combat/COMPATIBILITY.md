# RPGRoll Combat — compatibilidad

«Probado» quiere decir visto funcionar en un servidor. El 2026-12-04 se probó con bots de mineflayer en un banco
local; el detalle está en [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md).

## Plataforma

| Qué | Estado |
|---|---|
| Paper 26.1.x | Probado en 26.1.2 con bots |
| Paper 26.3 | Arranque limpio y comandos por RCON. Falta jugar con un cliente |
| Java | 25 |
| Folia, Spigot | No |
| Cliente Java | Vanilla, sin mods. Probado con bots, no con un cliente real |
| Bedrock (Geyser) | Aplazado. No se ha mirado ningún control táctil |

## Módulos de RPGRoll

| Módulo | Cómo se conecta | Estado |
|---|---|---|
| Lib | Obligatoria. **Necesita la versión que trae `MeleeHit`** | Probado; también solo con Lib y Combat |
| Items | Marca del ítem, bono de daño proporcional y durabilidad. **La Items nueva necesita la Lib nueva** | Probado: la durabilidad en área. El bono, solo en pruebas automáticas |
| Extras | Su stamina | Probado |
| Effects | Sus estados al golpear | Probado (sangrado) |
| Guilds | Aliados, por reflexión | Probado con un team |
| Enchantments, Mobs, Dungeons, Ascension, core | Sin código propio: ven un golpe vanilla | Sin probar |
| Magic | Nada todavía. Un arma con hechizo en el clic izquierdo haría las dos cosas | Sin probar |

Lib, Items y Combat se publican juntos.

## Otros plugins

| Plugin | Qué se espera | Estado |
|---|---|---|
| WorldGuard, GriefPrevention | Cancelan el golpe vanilla, así que protegen igual | Sin probar |
| MythicMobs | Sus criaturas son entidades normales | Sin probar |
| Citizens | Los NPC se golpean sin mirar PvP ni aliados | Sin probar |
| GrimAC y otros anticheat | Los golpes los da el servidor, sin paquetes de alcance. El impulso de algunos ataques usa la velocidad normal de Bukkit | Sin probar |
| ItemsAdder, Oraxen, Nexo | Sus armas pelean según el material | Sin adaptador propio |
| LuckPerms | Permisos normales | — |

## Limitaciones conocidas

- **Animación.** Sin mods, el cliente solo sabe mover el brazo: corte o estocada, con duración propia en las
  armas de Combat. Un resource pack no puede cambiar las animaciones del jugador.
- **Latencia.** El servidor mira dónde están los objetivos en el tick del impacto. Solo lo suaviza
  `hitbox-margin`.
- **Indicador de ataque.** El del cliente sigue enseñando la recarga vanilla, que Combat no usa.
- **Filo arrasador.** No hace nada con un arma de Combat: el barrido vanilla se sustituye.
- **Lanzas vanilla.** Quedan fuera: atacan por otro camino y Paper no avisa antes.
- **Dragón del End.** Se golpea por partes y lo lleva vanilla.
- **Stamina de Extras.** Si una habilidad te da stamina justo en el golpe, se pierde: Combat repone el valor de
  antes del impacto.
