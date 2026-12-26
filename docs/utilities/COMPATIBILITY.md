# RPGRoll Utilities — Compatibilidad

Estado: Fase 0 (2026-11-25). «Verificado» exige prueba en un servidor real con la versión indicada.
Hasta entonces, todo es «Sin verificar».

## 1. Plataforma

| Componente | Versión | Estado | Fuente |
|---|---|---|---|
| Paper | 26.3 build 262 (STABLE, 2026-11-24) | Probado en el banco por RCON (fases 1–3) y en el cliente de Sack (fases 2 y 3) | fill.papermc.io v3, consultado el 2026-11-25 |
| Paper | 26.1.2 build 74 (main de Sackito) | Probado en el banco con bots (fases 1–4A) | memoria sackito-network |
| API de compilación | `paper-api:26.1.1.build.29-alpha` (la del resto de RPGRoll) | Elegida | `build-logic` |
| Java | 25 (mínimo de Paper 26.3) | Toolchain 25 ya configurado en RPGRoll | fill.papermc.io |
| Folia | — | No soportado | Decisión de diseño |
| Bedrock (Geyser/Floodgate) | — | Pospuesto por Sack (2026-11-25) | — |

## 2. Dependencias propias

| Plugin | Relación | Estado |
|---|---|---|
| RPGRoll-Lib | `depend` obligatorio, **1.1.16 o más** | Publicada el 2026-12-21 |
| SackResourcePack | `softdepend` para el pack | Disponible |
| RPGRoll-Recipes | `softdepend`: visor completo | **Probado con 1.1.9 en la fase 3** (banco en 26.1.2 y 26.3, y cliente). Recibe las 106 recetas (45 de mesa, la primera mesa y 60 de compresión) como fuente `RPGRoll-Utilities`, enseña cada paso de compresión una vez y se actualiza tras `/rpgu reload`. `/rpgu recipes` y la sección del menú abren su visor si el jugador tiene `rpgrollrecipes.use`; si no, el básico. Fallos suyos encontrados: no cierra su visor con `/bukkit:reload confirm` y se pueden sacar sus iconos, que valen como ingredientes (C7, `QA.md`); y enseña las mesas como rejilla de cobre sin modelo, porque usa el material del icono (`RecipeGUI.java:115`). Desactivarlo en marcha está sin probar. **Fase 4A (26.1.2, banco):** con RPGRoll-Utilities-Machines recibe 172 recetas (45 + 8 de mesa, la primera mesa, 60 de compresión y 58 de máquina); las que una máquina importa del horno o de la compresión no se repiten |
| RPGRoll-Guilds | `softdepend`: equipos | Disponible; API por inspeccionar en la fase 7 |
| RPGRoll-Items | `softdepend`: menas como materiales | Disponible; `ore` por inspeccionar en la fase 2 |
| RPGRoll-Machines | `softdepend`: Cantera con RE | Disponible; gancho por diseñar en la fase 9 |
| RPGRoll-Structures | `softdepend`: multibloques por planos | Bloqueado hasta que Structures publique su API (su plan 4) |
| RPGRoll-Mobs, RPGRoll-Quests | `softdepend` | Por inspeccionar en las fases 8 y 12 |

## 3. Integraciones externas

Ninguna se declara compatible sin probarla con el plugin real (regla del prompt).

| Plugin | Uso previsto | Fase | Estado |
|---|---|---|---|
| Vault | Costes, compras y reembolsos | 1 | Ya usado por RPGRoll (`VaultEconomy`); sin probar en Utilities |
| LuckPerms | Solo permisos estándar (sin API) | 1 | Sin probar |
| WorldGuard, GriefPrevention | Protección vía `Protection` de la Lib | 1 | La Lib ya los soporta; sin probar en Utilities |
| PlaceholderAPI | Placeholders de energía, investigación y dispositivos | 12 | Sin verificar |
| WorldEdit/FAWE | Selecciones para multibloques; reconciliación ante ediciones | 1/12 | Sin verificar |
| MythicMobs | Mobs, jefes, drops y requisitos de investigación | 8 | Structures ya lo usa; sin verificar aquí |
| ItemsAdder, Oraxen, Nexo | Proveedores de modelos e ítems | 12 | API sin verificar |
| DeluxeMenus | Abrir menús con comandos | 12 | Sin verificar |
| ExecutableBlocks | Interacciones | 12 | Sin verificar |
| AdvancedCrates, CrateReloaded | Recompensas | 12 | Sin verificar si exponen API |
| CoreProtect | Registro de roturas de máquinas (vía `MachineBreakEvent`) | 9 | Funciona con la Cantera; sin verificar aquí |

## 4. Matriz por funcionalidad

La matriz por ítem está en FEATURES.md (columnas «Java» y «Bedrock»). Resumen de limitaciones de la
plataforma (solo Java):

| Función | Limitación | Alternativa |
|---|---|---|
| Bloques propios | Sin mods en el cliente no existen bloques nuevos | Portador vanilla + `ItemDisplay` con modelo |
| Fluidos | No son líquidos vanilla | Fluidos virtuales en mB; se muestran en el menú y en el modelo del tanque |
| Animación de tuberías | Una entidad por ítem en tránsito sería inviable | Destello en los extremos con tope (`effects.pipes`); nada de entidades por ítem |
| Cofres para las tuberías (fase 5A) | Valen el cofre normal, el trampa, los de cobre y el barril, también dobles. No valen la tolva, el soltador, la caja de shulker ni el cofre de Ender, ni los cofres de otros plugins que no sean un bloque del juego | Una máquina o un cofre al lado |
| Otro plugin o un comando que cambia un cofre sin avisar (fase 5A) | Si hay una caída antes de que se guarde el chunk, al cofre nuevo se le pueden aplicar movimientos del anterior | Queda en `u_audit` como `chest.fixed` o `chest.missing` |
| Silenciadores de área o personales | Paper no filtra sonidos por jugador sin paquetes | Requiere ProtocolLib o PacketEvents; viabilidad por verificar en la fase 9 |
| Búsqueda en el menú | El inventario no tiene campo de texto | Búsqueda por chat (`ChatPromptManager` de la Lib) o por yunque |
| Recetas en el libro vanilla | Al pasar de la fase 2 a la 3, las claves de compresión cambian de `rpgroll_utilities:*` a `rpgroll-utilities:*` | Vanilla borra las viejas del libro de cada jugador al entrar, con una línea ERROR por receta en el log. Las nuevas se vuelven a registrar tras cada `/minecraft:reload` |
