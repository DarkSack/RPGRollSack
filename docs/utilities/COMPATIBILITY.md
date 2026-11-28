# RPGRoll Utilities — Compatibilidad

Estado: Fase 0 (2026-11-25). «Verificado» exige prueba en un servidor real con la versión indicada.
Hasta entonces, todo es «Sin verificar».

## 1. Plataforma

| Componente | Versión | Estado | Fuente |
|---|---|---|---|
| Paper | 26.3 build 262 (STABLE, 2026-11-24) | Existe; plugin sin probar | fill.papermc.io v3, consultado el 2026-11-25 |
| Paper | 26.1.2 build 74 (main de Sackito) | Objetivo de prueba; sin probar | memoria sackito-network |
| API de compilación | `paper-api:26.1.1.build.29-alpha` (la del resto de RPGRoll) | Elegida | `build-logic` |
| Java | 25 (mínimo de Paper 26.3) | Toolchain 25 ya configurado en RPGRoll | fill.papermc.io |
| Folia | — | No soportado | Decisión de diseño |
| Bedrock (Geyser/Floodgate) | — | Pospuesto por Sack (2026-11-25) | — |

## 2. Dependencias propias

| Plugin | Relación | Estado |
|---|---|---|
| RPGRoll-Lib | `depend` obligatorio | Disponible (tienda 1.1.13; 1.1.14 local sin commit) |
| SackResourcePack | `softdepend` para el pack | Disponible |
| RPGRoll-Recipes | `softdepend`: visor completo | Disponible |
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
| Animación de tuberías | Una entidad por ítem en tránsito sería inviable | Partículas opcionales con tope; nada de entidades por ítem |
| Silenciadores de área o personales | Paper no filtra sonidos por jugador sin paquetes | Requiere ProtocolLib o PacketEvents; viabilidad por verificar en la fase 9 |
| Búsqueda en el menú | El inventario no tiene campo de texto | Búsqueda por chat (`ChatPromptManager` de la Lib) o por yunque |
