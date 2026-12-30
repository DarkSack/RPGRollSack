# RPGRoll Utilities — Registro maestro de funcionalidades

Generado el 2026-11-25 a partir del prompt maestro (Fase 0). A partir de ahora se edita a mano: actualizar cada fila al cambiar su estado.

Estados: Pendiente · Diseñado · En desarrollo · Implementado · En pruebas · Validado · Bloqueado.

Columnas Receta, Modelo, Textura, GUI, Implementación y Pruebas: `—` = aún no existe. Java: estado de la verificación en Paper. Bedrock: pospuesto por decisión de Sack (2026-11-25).

Nivel `—` = infraestructura sin nivel. «energy» / «materials» = usa esos paquetes de la base RPGRoll-Utilities (toda expansión exige la base). Ningún elemento se quita del alcance sin permiso de Sack.


Total: 384 elementos. (Once de Almacenamiento salen el 2026-12-28, aprobado por Sack con el diseño de la fase 6: `chest_copper`, `chest_obsidian`, `digital_controller`,
`network_connector`, `importer`, `exporter`, `storage_interface`, `external_storage`, `terminal_pattern`, `terminal_crafting` y `storage_security`. `sorter`, de Transporte, sale el 2026-12-26: lo hace ya `auto_sorter`; decidido por Sack con el diseño de la fase 5.)


## Núcleo

Plugin: RPGRoll-Utilities · 32 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `core_item_registry` | Registro de ítems | — | Lib | En pruebas | — | — | — | — | Fase 1 | Unitarias + banco T13 (/dar, /rpgu give) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | — |
| `core_device_registry` | Registro de bloques y dispositivos | — | Lib | En pruebas | — | — | — | — | Fase 1 | Unitarias + banco T13 3.1–3.8 | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | Portador vanilla + ItemDisplay |
| `core_energy_service` | Sistema energético universal (RE) | — | core | En pruebas | — | — | — | — | Fase 2 | Unitarias + Banco T12 (red de 200, partición, dueños, confianza, persistencia, carga) | 26.1.2: banco con bots; 26.3: solo carga | Pospuesto | Reparte cada 10 ticks; `reload` aplica intervalo y pérdida, pero la transferencia de los cables y las capacidades piden reiniciar |
| `core_recipe_registry` | Registro de recetas | — | core | En pruebas | — | — | — | — | Fase 3 | Unitarias + banco F3 (A3, A11–A13, B4, C1–C5) | 26.1.2: banco con bots; 26.3: RCON y cliente | Pospuesto | `recipes.yml` (45 recetas) más la primera mesa y la compresión en la mesa vanilla. El control de ciclos no ve la compresión (aviso en `recipes.yml`). Desde la 4A una expansión añade las suyas con `registerRecipes` (un YAML propio) |
| `core_blocks_yaml` | Bloques en YAML (`blocks/`, un archivo por bloque) | — | core_device_registry, core_recipe_registry | En pruebas | — | Genérico | Genérica | Fondo genérico | Fase 4B-1 | Unitarias + banco 4B-1 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | `type: machine` y, desde la 4B-2, `tank` y `pump`. Nombre, aspecto y recetas con `/rpgu reload`; tipo, nivel y ranuras al reiniciar. Borrado no vuelve (`.copied`). Ranuras de menos: contenido escondido, no borrado |
| `core_research` | Sistema de investigación | — | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `core_progression` | Progresión T1–T5 | — | core_research | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `core_player_data` | Gestión de jugadores | — | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `core_persistence` | Persistencia SQLite/MariaDB + migraciones | — | core | En pruebas | — | — | — | — | Fase 1 | Unitarias + banco T13 (reinicio, backup/restore) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | MySQL sin probar en banco |
| `core_journal` | Diario de transacciones mundo+base | — | core_persistence | En pruebas | — | — | — | — | Fase 1 | Unitarias + banco T13 (halt tras diario, rollback, copia) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | — |
| `core_scheduler` | Planificador central con presupuesto | — | core | En pruebas | — | — | — | — | Fase 1 | Unitarias + carga 1200 (perf/fase1.md) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | Volcado ~1–17 ms tras B1 (antes 55–178 ms) |
| `core_gui` | Sistema de GUI base (InventoryGUI + MenuSkin) | — | Lib | En pruebas | — | — | — | Sí | Fase 1 | Banco T13 (menú del dispositivo, admin, confirmar) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | Fondos dibujados propios (familia forja) en el pack del jar desde la fase 3, con `menus.pack: auto`; vistos en el cliente |
| `core_integrations` | Gestor de integraciones | — | core | En pruebas | — | — | — | — | Fase 1 | Banco T13 (GP real; WG presente) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | Solo detección; Guilds en fase 7 |
| `core_api` | API pública y eventos | — | core | Implementado | — | — | — | — | Fase 1 | Unitarias | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | La usa RPGRoll-Utilities-Machines (fase 4A), que no importa nada más de la base |
| `core_permissions` | Permisos granulares rpgutilities.* | — | core | En pruebas | — | — | — | — | Fase 1 | Banco T13 3.6 (ajeno, trust) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | — |
| `core_resourcepack` | Gestión del pack embebido | — | SackResourcePack (soft) | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `core_admin` | Administración (GUI y comandos) | — | core | En pruebas | — | — | — | Sí | Fase 1 | Banco T13 (machine list/recover/remove, backup, restore, audit) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | — |
| `core_diagnostics` | Diagnóstico y rendimiento | — | core | En pruebas | — | — | — | — | Fase 1 | Banco T13 (inspect, performance, validate, integrations) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | — |
| `core_upgrades` | Servicio universal de mejoras | — | core | En pruebas | — | — | — | — | Fase 4A | Unitarias + banco 4A (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Solo en las máquinas de recetas: velocidad, eficiencia y paralelo, de un nivel. Los demás tipos, con las fases que los usen |
| `core_fluids` | Fluidos virtuales (mB) | — | core | En pruebas | — | Icono | Sí | Iconos en los menús | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | No son líquidos vanilla. `fluids.yml`: ocho fluidos, editable. Pasan por las mismas caras que los ítems. Un fluido sin cubo no se puede sacar a mano |
| `core_multiblock` | Servicio de multibloques | — | core | En pruebas | — | Sí | Sí | Sí | Fase 4E | Unitarias + banco 4E (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Máquinas de `blocks/` con `type: multiblock`, de hasta 7×7×7; el controlador va abajo y al frente |
| `core_offline_sim` | Simulación offline agregada | — | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Solo máquinas con OfflineSimulationProvider |
| `core_audit` | Auditoría | — | core_persistence | En pruebas | — | — | — | — | Fase 1 | Banco T13 (copy-rejected, stale-row, admin.*) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | — |
| `core_recipe_viewer` | Visor de recetas básico | — | core_recipe_registry | En pruebas | — | — | — | Sí | Fase 3 | Unitarias + banco F3 (A9, C3) + cliente | 26.1.2: banco con bots; 26.3: RCON y cliente | Pospuesto | Con RPGRoll-Recipes y `rpgrollrecipes.use` se abre el suyo. El básico se probó en el cliente sin `rpgrollrecipes.use`; su fondo dibujado está sin ver allí |
| `core_guide` | Guía tecnológica en el juego | — | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `core_menu_main` | Menú principal /rpgu menu | — | core_gui | En pruebas | — | — | — | Sí | Fase 1 | Banco T13 (/rpgu admin) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | Secciones de recetas (fase 3) y de admin, en una rejilla de 7×4 (máx. 28) |
| `core_menu_faces` | GUI de configuración de caras | — | core_gui | En pruebas | — | — | — | Sí | Fase 4A | Unitarias + banco 4A (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Solo ítems y solo entre dispositivos pegados; las tuberías son de la fase 5. La cara cambia en orden Entrada, Salida y Cerrada: al pasar por Salida puede mover algo al vecino |
| `core_menu_network` | GUI de redes | — | core_energy_service | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `core_menu_research` | GUI de investigación | — | core_research | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `core_menu_admin` | GUI administrativa | — | core_admin | En pruebas | — | — | — | Sí | Fase 1 | Banco T13 (pausa, reanudar, eliminar) | 26.1.2: banco con bots; 26.3: RCON | Pospuesto | — |
| `core_profiles` | Perfiles de balance | — | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `core_balance_reports` | Informes de balance | — | core_audit | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `research_station` | Estación de investigación | T1 | core_research | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |

## Energía

Plugin: RPGRoll-Utilities (base; paquete energy) · 32 elementos

Desde la parte «dispositivos de la base en YAML» (2026-12-05), los cables T1–T3, los cinco generadores hechos, las tres baterías, la estación de carga y las tres mesas salen de `blocks/<id>.yml`, con sus cifras, combustibles, nombres y receta: se cambian, se copian con otro id y se quitan como las máquinas. Las mesas no se copian ni se quitan.

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `gen_coal` | Generador de carbón | T1 | core | Implementado | Mesa T1 | Sí | Sí | Sí | Fase 2 | Unitarias; modelo visto en el cliente 26.3; receta: banco F3 A3 | Sin verificar | Pospuesto | — |
| `gen_combustion` | Generador de combustión | T2 | core_fluids | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 100 RE/t y 1 mB de combustible por tick. Desde los dispositivos en YAML su receta viene en `blocks/gen_combustion.yml`, también en un servidor ya instalado |
| `gen_thermal` | Generador térmico | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Diferencia de temperatura por bloques vecinos (lava/hielo) |
| `gen_lava` | Generador de lava | T1 | core | Implementado | Mesa T1 | Sí | Sí | Sí | Fase 2 | Unitarias; modelo visto en el cliente 26.3; receta: banco F3 A3 | Sin verificar | Pospuesto | Con cubos de lava (devuelve el cubo vacío) o, desde la 4B-2, con la lava de su depósito, que entra por las caras |
| `gen_hydro` | Generador hidráulico | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Agua que fluye junto al bloque |
| `gen_wind` | Generador eólico | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Altura y cielo abierto |
| `solar_panel` | Panel solar | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + Banco T12 (produce de día y reparte antes a consumidores que a almacenes); receta: banco F3 A3 | 26.1.2: banco con bots; 26.3: solo carga | Pospuesto | Necesita luz de cielo 15 encima, ninguna rejilla de cobre encerada en su columna y que no haya tormenta |
| `lunar_panel` | Panel lunar | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `gen_food` | Generador de alimentos | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `gen_potion` | Generador de pociones | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `gen_xp` | Generador de experiencia | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `gen_redstone` | Generador de redstone | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `gen_biomass` | Generador de biomasa | T1 | core | Implementado | Mesa T1 | Sí | Sí | Sí | Fase 2 | Unitarias; modelo visto en el cliente 26.3; receta: banco F3 A3 | Sin verificar | Pospuesto | Ítems orgánicos de `fuels` en `blocks/gen_biomass.yml` (sin fluidos) |
| `gen_ender` | Generador de Ender | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `gen_explosive` | Generador explosivo | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Sin explosión real en el mundo |
| `gen_arcane` | Generador mágico | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Lo aporta Arcane si está; si no, solo receta base |
| `reactor_industrial` | Reactor industrial (multibloque) | T4 | core_multiblock | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `reactor_advanced` | Reactor avanzado (multibloque) | T5 | core_multiblock | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `gen_quantum` | Generador cuántico | T5 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `battery_portable` | Batería portátil | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + Banco T12 (carga y descarga en la estación, guardado inmediato y docker kill); receta: banco F3 A3 | 26.1.2: banco con bots; 26.3: sin probar | Pospuesto | La carga no va firmada en el ítem: vive en la base (`u_item_energy`) por el UUID de su PDC; una copia del ítem comparte esa reserva y no crea RE. La lore enseña la última carga vista y puede ir desfasada en una copia |
| `energy_cell` | Celda energética | T1 | core | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 2 | Unitarias + Banco T12; receta: banco F3 A3 | 26.1.2: banco con bots; 26.3: solo carga | Pospuesto | — |
| `battery_bank` | Banco de baterías | T2 | core | Implementado | Mesa T2 | Sí | Sí | Sí | Fase 2 | Unitarias; modelo visto en el cliente 26.3; receta: banco F3 A3 | Sin verificar | Pospuesto | — |
| `accumulator_industrial` | Acumulador industrial | T3 | core | Implementado | Mesa T3 | Sí | Sí | Sí | Fase 2 | Unitarias; modelo visto en el cliente 26.3; receta: banco F3 A3 | Sin verificar | Pospuesto | — |
| `energy_core` | Núcleo energético multibloque | T5 | core_multiblock | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `charging_station` | Estación de carga | T1 | core | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 2 | Unitarias + Banco T12 (FILL/DRAIN, rotura y descarga con docker kill sin crear RE); receta: banco F3 A3 | 26.1.2: banco con bots; 26.3: solo carga | Pospuesto | Una batería portátil en la ranura 0 |
| `wireless_charger` | Cargador inalámbrico | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `energy_meter` | Medidor energético | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + Banco T12 (celda y cable); receta: banco F3 A3 | 26.1.2: banco con bots; 26.3: sin probar | Pospuesto | Aspecto y uso vistos en el cliente 26.3 |
| `network_controller` | Controlador de red | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `energy_switch` | Interruptor energético | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `energy_limiter` | Limitador energético | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `energy_cable` | Cable energético (T1–T5) | T1 | core | En pruebas | Mesa T1, T2 y T3 (×4 cada una) | Sí | Sí | Sí | Fase 2 (T1–T3) | Unitarias + Banco T12 (200 cables, rotura con clic izquierdo, 256 por chunk); receta: banco F3 A3 | 26.1.2: banco con bots; 26.3: solo carga | Pospuesto | En Energy (no en Transport) para que las máquinas funcionen sin Transport. T4–T5 pendientes. Dos piezas de dueños distintos solo se unen con acceso en las dos puntas (PUBLIC en ambas o confianza mutua con TRUSTED). Los brazos se dibujan también hacia una pieza ajena no unida (solo visual). Orientación de brazos por ver en el cliente |
| `wireless_energy_link` | Enlace energético inalámbrico | T4 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |

## Materiales

Plugin: RPGRoll-Utilities (base; paquete materials) · 50 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `dust_iron` | Polvo de hierro | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `dust_gold` | Polvo de oro | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `dust_copper` | Polvo de cobre | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `dust_coal` | Polvo de carbón | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `dust_diamond` | Polvo de diamante | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. Nivel 2 en materials.yml desde la fase 3 (un materials.yml anterior conserva el 1 en el ítem) |
| `dust_obsidian` | Polvo de obsidiana | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. Nivel 2 en materials.yml desde la fase 3 (un materials.yml anterior conserva el 1 en el ítem) |
| `plate_metal` | Placas metálicas | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `gear` | Engranajes | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `screw` | Tornillos | T1 | core | En pruebas | Mesa T1 (×4) | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `rod` | Varillas | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `wire` | Cables (componente) | T1 | core | En pruebas | Mesa T1 (×2) | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `coil` | Bobinas | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `circuit_basic` | Circuito básico | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `casing_basic` | Carcasa de máquina básica | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `ingot_steel` | Acero | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `ingot_bronze` | Bronce | T2 | core | En pruebas | Mesa T2 (×2) | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `alloy_conductive` | Aleación conductora | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `alloy_reinforced` | Aleación reforzada | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `plate_industrial` | Placa industrial | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `circuit_advanced` | Circuito avanzado | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `motor` | Motor | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `piston_industrial` | Pistón industrial | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `cell_component` | Celda energética (componente) | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `electronic_component` | Componentes electrónicos | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `processor` | Procesador | T3 | core | En pruebas | Mesa T3 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `processor_advanced` | Procesador avanzado | T3 | core | En pruebas | Mesa T3 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `casing_industrial` | Carcasa industrial | T2 | core | En pruebas | Mesa T2 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `casing_advanced` | Carcasa avanzada | T3 | core | En pruebas | Mesa T3 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `crystal_energy` | Cristal energético | T3 | core | En pruebas | Mesa T3 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `alloy_ender` | Aleación de Ender | T3 | core | En pruebas | Mesa T3 | Sí | Sí | — | Fase 2 | Unitarias + banco F3 (A3: las 45 recetas) | 26.1.2: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla |
| `silicon` | Silicio | T3 | core | En pruebas | Separadora | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. Intermedio de la 4C (no estaba en el catálogo). |
| `wafer_silicon` | Oblea de silicio | T3 | core | En pruebas | Cortadora | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. Intermedio de la 4C (no estaba en el catálogo). |
| `graphite` | Grafito | T3 | core | En pruebas | Centrifugadora | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. Intermedio de la 4C (no estaba en el catálogo). |
| `dust_enriched_iron` | Polvo de hierro enriquecido | T3 | core | En pruebas | Enriquecedora | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. Intermedio de la 4C (no estaba en el catálogo). |
| `dust_enriched_gold` | Polvo de oro enriquecido | T3 | core | En pruebas | Enriquecedora | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. Intermedio de la 4C (no estaba en el catálogo). |
| `dust_enriched_copper` | Polvo de cobre enriquecido | T3 | core | En pruebas | Enriquecedora | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. Intermedio de la 4C (no estaba en el catálogo). |
| `scrap` | Chatarra | T2 | core | En pruebas | Recicladora | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. Intermedio de la 4C (no estaba en el catálogo). |
| `material_dense` | Material de alta densidad | T4 | core | En pruebas | Compactadora | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. |
| `circuit_quantum` | Circuito cuántico | T4 | core | En pruebas | Ensambladora | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. |
| `core_advanced` | Núcleo avanzado | T4 | core | En pruebas | Mesa T4 | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. |
| `processor_quantum` | Procesador cuántico | T4 | core | En pruebas | Ensambladora | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. |
| `component_dimensional` | Componente dimensional | T4 | core | En pruebas | Mesa T4 | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. |
| `crystal_stabilized` | Cristal estabilizado | T5 | core | En pruebas | Fabricadora molecular | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. |
| `essence_arcane` | Esencia arcana | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `soul_fragment` | Fragmento de alma | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `crystal_magic` | Cristal mágico | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `dust_arcane` | Polvo arcano | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `catalyst` | Catalizador | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `core_infusion` | Núcleo de infusión | T4 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `material_transcendent` | Material trascendental | T5 | core | En pruebas | Fabricadora molecular | Sí | Sí | — | Fases 4C-1 y 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Ítem con modelo y nombre en los tres idiomas. Bloqueado en recetas y usos vanilla. |
| `ore_integration` | Minerales de RPGRoll-Items/ItemsAdder/Oraxen/Nexo | — | RPGRoll-Items (soft) | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Sin generación nueva en el mundo sin autorización |
| `compressed_x1` | Compresión simple | T1 | core | En pruebas | 3×3 y 1 casilla | Sí | Sí | — | Fase 2 | Unitarias + Banco T12 (mayúsculas+clic en mesa, crafter, ida y vuelta 9^5) | 26.1.2: banco con bots; 26.3: sin probar | Pospuesto | x1 = 9 bloques de cobblestone, dirt, gravel, sand, netherrack o cobbled_deepslate (materials.yml). Textura pintada |
| `compressed_x2` | Compresión doble | T1 | core | En pruebas | 3×3 y 1 casilla | Sí | Sí | — | Fase 2 | Unitarias + Banco T12 (mayúsculas+clic en mesa, crafter, ida y vuelta 9^5) | 26.1.2: banco con bots; 26.3: sin probar | Pospuesto | x2 = 81 bloques de cobblestone, dirt, gravel, sand, netherrack o cobbled_deepslate (materials.yml). Textura pintada |
| `compressed_x3` | Compresión triple | T2 | core | En pruebas | 3×3 y 1 casilla | Sí | Sí | — | Fase 2 | Unitarias + Banco T12 (mayúsculas+clic en mesa, crafter, ida y vuelta 9^5) | 26.1.2: banco con bots; 26.3: sin probar | Pospuesto | x3 = 729 bloques de cobblestone, dirt, gravel, sand, netherrack o cobbled_deepslate (materials.yml). Textura pintada |
| `compressed_x4` | Compresión cuádruple | T2 | core | En pruebas | 3×3 y 1 casilla | Sí | Sí | — | Fase 2 | Unitarias + Banco T12 (mayúsculas+clic en mesa, crafter, ida y vuelta 9^5) | 26.1.2: banco con bots; 26.3: sin probar | Pospuesto | x4 = 6 561 bloques de cobblestone, dirt, gravel, sand, netherrack o cobbled_deepslate (materials.yml). Textura pintada |
| `compressed_adv` | Compresión avanzada | T3 | core | En pruebas | 3×3 y 1 casilla | Sí | Sí | — | Fase 2 | Unitarias + Banco T12 (mayúsculas+clic en mesa, crafter, ida y vuelta 9^5) | 26.1.2: banco con bots; 26.3: sin probar | Pospuesto | x5 = 59 049 bloques de cobblestone, dirt, gravel, sand, netherrack o cobbled_deepslate (materials.yml). Textura pintada. Hecha como x5; si «avanzada» era otra cosa, lo decide Sack |
| `upgrade_items` | Ítems de mejora (velocidad, eficiencia, capacidad, alcance, producción, paralelo, cooldown, transferencia, filtrado, offline, resistencia, automatización, silencio) T1–T5 | T1 | core_upgrades | En desarrollo | Mesas T2 y T3 | Sí | Sí | — | Fase 4A (parcial) | Unitarias + banco 4A (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Hechas: velocidad, eficiencia (T2) y paralelo (T3), de un nivel. Capacidad aplazada; el resto, con sus fases |

## Recetas y estaciones

Plugin: RPGRoll-Utilities (núcleo) + expansiones · 8 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `station_tech_basic` | Mesa tecnológica básica | T1 | core_recipe_registry | En pruebas | Mesa vanilla (4 cobres, 1 hierro, 1 mesa de trabajo y 3 piedras) | Sí | Sí | Sí | Fase 3 | Unitarias + banco F3 (A1–A8, D2) + cliente | 26.1.2: banco con bots; 26.3: RCON y cliente | Pospuesto | Sin energía. Hace las recetas T1. Toma los ingredientes de las 36 casillas del jugador y nunca guarda ítems |
| `station_industrial` | Mesa industrial | T2 | core_recipe_registry | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 3 | Unitarias + banco F3 (A2–A8, D2) + cliente | 26.1.2: banco con bots; 26.3: RCON y cliente | Pospuesto | Recetas T1 y T2; 1000 RE por receta T2 (búfer de 100 000 RE). Conserva su RE al romperla |
| `station_advanced` | Mesa avanzada | T3 | core_recipe_registry | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 3 | Unitarias + banco F3 (A2–A8, D2) + cliente | 26.1.2: banco con bots; 26.3: RCON y cliente | Pospuesto | Recetas T1–T3; 10 000 RE por receta T3 (búfer de 1 000 000 RE). Conserva su RE al romperla |
| `station_assembler_tech` | Ensambladora tecnológica | T3 | core_recipe_registry | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `station_quantum` | Mesa de fabricación cuántica | T4 | core_recipe_registry | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4C-1 | Unitarias + banco 4C-1 y 4C-2 + cliente (`QA.md`) | 26.1.2: banco con bots; 26.3: banco y cliente | Pospuesto | Recetas T1–T4; 100 000 RE por receta T4 (búfer de 10 000 000 RE) |
| `station_infusion` | Mesa de infusión | T3 | core_recipe_registry | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | La aporta Arcane |
| `station_modular_tools` | Estación de herramientas modulares | T2 | core_recipe_registry | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | La aporta Tools |
| `recipe_types` | Tipos: vanilla, personalizado, industrial, trituración, fundición, aleación, compactación, purificación, infusión, transmutación, fluidos, ensamblaje, investigación, multibloque | — | core_recipe_registry | En desarrollo | — | — | — | — | Fases 3 y 4A (parcial) | Unitarias + banco 4A (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Hechos: vanilla, de mesa, horno, trituración, aleación, compactación y prensa. Los demás llegan con sus fases |

## Máquinas

Plugin: RPGRoll-Utilities-Machines · 42 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `crusher` | Trituradora | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4A | Unitarias + banco 4A (`QA.md`) | 26.1.2: banco con bots | Pospuesto | 2 polvos por mineral. Las salidas con probabilidad existen desde la 4B-2 (`extra`), pero la trituradora no las usa |
| `pulverizer` | Pulverizadora | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Tintes, hilo, arena, azúcar y chatarra → polvo de hierro |
| `furnace_electric` | Horno eléctrico | T1 | energy, materials | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 4A | Unitarias + banco 4A (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Además de sus recetas, las de horno del juego (solo las de `minecraft`), sin experiencia |
| `furnace_industrial` | Horno industrial (multibloque) | T3 | core_multiblock | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4E | Unitarias + banco 4E (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 3×3×3 y 26 carcasas industriales. Las recetas del horno eléctrico, de 32 en 32; una tanda es de una sola receta |
| `alloy_smelter` | Fundidora de aleaciones | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4A | Unitarias + banco 4A (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Da el doble que la mesa con los mismos ingredientes |
| `compactor` | Compactadora | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4A | Unitarias + banco 4A (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Hace también los comprimidos. Restos de menos de 9 en las tres entradas la dejan parada hasta sacarlos a mano |
| `decompactor` | Descompactadora | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Bloques, lingotes y comprimidos al revés (`import: decompression`) |
| `enricher` | Enriquecedora | T3 | energy, materials | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | 3,5 polvos de media por mineral bruto y 2 000 mB de agua destilada |
| `ore_washer` | Lavadora de minerales | T3 | core_fluids | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 2,5 polvos de media por mineral y 1 000 mB de agua |
| `purifier` | Purificadora | T3 | core_fluids | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 3 polvos por mineral y 1 000 mB de agua destilada. Prevista como T4; es T3 hasta que exista la T4 |
| `separator` | Separadora | T3 | energy, materials | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | El cuarzo y las pepitas salen a veces (`extra`) |
| `centrifuge` | Centrifugadora | T3 | energy, materials | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Un depósito de entrada y otro de salida |
| `press_industrial` | Prensa industrial | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4A | Unitarias + banco 4A (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Cada ingrediente va en una sola ranura |
| `cutter` | Cortadora | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Lo que sale de cada bloque se elige con el reloj de su menú |
| `extruder` | Extrusora | T2 | core_fluids | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | La receta se elige con el reloj de su menú y vale desde la operación siguiente |
| `crystallizer` | Cristalizadora | T3 | core_fluids | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | — |
| `refinery` | Refinadora | T3 | core_fluids | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Solo crudo → combustible |
| `liquefier` | Licuadora | T3 | core_fluids | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | El crudo sale del carbón, no de la biomasa |
| `solidifier` | Solidificadora | T3 | core_fluids | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | — |
| `assembler` | Ensambladora | T3 | energy, materials | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Seis entradas, cada ingrediente en la suya |
| `recycler` | Recicladora | T3 | energy, materials | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Solo las piezas de `recycle.items`; devuelve como mucho la mitad. No acepta piezas con nombre propio ni encantamientos |
| `molecular_fabricator` | Fabricadora molecular | T5 | energy, materials | En pruebas | Mesa T4 | Sí | Sí | Sí | Fase 4C-2 | Unitarias + banco 4C-2 (`QA.md`) | 26.3: banco con bots | Pospuesto | Hasta 5 000 000 RE por operación |
| `mechanical_user` | Usuario mecánico | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4D-2 | Unitarias + banco 4D-2 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Siete acciones, y se quitan las que no se quieran: abonar, labrar, camino, descortezar, rascar, encerar y colmenas |
| `mechanical_miner` | Minero mecánico | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4D-2 | Unitarias + banco 4D-2 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Rompe el bloque de delante con `MachineBreakEvent`; no toca los que guardan algo |
| `block_placer` | Colocador de bloques | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4D-2 | Unitarias + banco 4D-2 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Solo bloques del juego sin modificar, de una pieza y que no guarden nada |
| `auto_crafter` | Fabricador automático | T3 | energy, materials | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4D-1 | Unitarias + banco 4D-1 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Repite una receta de la mesa de crafteo marcada en su patrón de 3×3; solo las del juego |
| `auto_enchanter` | Encantador automático | T3 | energy, materials | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4D-1 | Unitarias + banco 4D-1 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Aplica libros encantados gastando experiencia, con las reglas del yunque; `enchantments.deny` prohíbe los que se quieran |
| `disenchanter` | Desencantador | T3 | energy, materials | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4D-1 | Unitarias + banco 4D-1 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Pasa cada encantamiento a un libro. Se apaga si está RPGRoll-Enchantments, que ya tiene el suyo (`disable-with`) |
| `repairer` | Reparadora | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4D-1 | Unitarias + banco 4D-1 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Un cuarto del desgaste por unidad de su material, como el yunque y sin experiencia |
| `distiller` | Destilador | T2 | core_fluids | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | — |
| `brewery_auto` | Cervecería automática | T3 | energy, materials | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 4D-1 | Unitarias + banco 4D-1 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Las pociones del juego, con botellas y agua, en una sola operación |
| `auto_fisher` | Pescador automático | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4D-2 | Unitarias + banco 4D-2 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Botín en su archivo; la Pescadora básica sigue en RPGRoll-Machines |
| `item_collector` | Recolector de objetos | T1 | energy, materials | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 4D-2 | Unitarias + banco 4D-2 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Filtro de nueve marcas; deja lo que tiene dueño |
| `xp_collector` | Recolector de experiencia | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4D-2 | Unitarias + banco 4D-2 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Guarda la experiencia como fluido, 20 mB por punto |
| `block_generator` | Generador de bloques | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4D-1 | Unitarias + banco 4D-1 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Tierra, grava, arena o arcilla con agua y energía |
| `auto_sorter` | Clasificador | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4D-1 | Unitarias + banco 4D-1 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Reparte por caras: ocho marcas en cada una; lo no marcado, por las que no tienen marcas |
| `auto_feeder` | Alimentador automático | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4D-2 | Unitarias + banco 4D-2 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Empareja y hace crecer a las crías hasta `max-animals`; no toca los animales de otros plugins |
| `industrial_detector` | Detector industrial | T2 | energy, materials | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4D-2 | Unitarias + banco 4D-2 (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Señal de redstone según cuántos jugadores, monstruos, animales o ítems hay |
| `multiblock_refinery` | Refinería (multibloque) | T4 | core_multiblock | En pruebas | Mesa T4 | Sí | Sí | Sí | Fase 4E | Unitarias + banco 4E (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 3×5×3 y 44 carcasas cuánticas. Crudo → combustible y grafito, y lo del destilador, de 16 en 16 |
| `multiblock_processor` | Procesador de minerales (multibloque) | T4 | core_multiblock | En pruebas | Mesa T4 | Sí | Sí | Sí | Fase 4E | Unitarias + banco 4E (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 5×3×3 y 44 carcasas cuánticas. 3,5 lingotes de media por mineral bruto con 2 000 mB de agua destilada, y lo de la enriquecedora, de 16 en 16 |
| `multiblock_assembler` | Ensambladora industrial (multibloque) | T4 | core_multiblock | En pruebas | Mesa T4 | Sí | Sí | Sí | Fase 4E | Unitarias + banco 4E (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 5×2×3 y 29 carcasas cuánticas. Núcleo avanzado, componente dimensional y lo de la ensambladora, de 8 en 8 |
| `structures_blueprints` | Construcción de multibloques por planos (RPGRoll-Structures) | — | RPGRoll-Structures (soft) | Bloqueado | — | — | — | — | — | — | Sin verificar | Pospuesto | Espera la API de Structures |

## Transporte

Plugin: RPGRoll-Utilities-Transport · 20 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `pipe_item` | Tubería de objetos | T1 | core | En pruebas | Mesa T1 (×4) | Sí | Sí | — | Fase 5A | Unitarias + banco 5A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Lleva objetos al instante; no guarda nada |
| `conduit_fluid` | Conducto de fluidos | T2 | core_fluids | En pruebas | Mesa T2 (×4) | Sí | Sí | — | Fase 5B | Unitarias + banco 5B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Varios líquidos a la vez; no guarda nada |
| `conduit_xp` | Conducto de experiencia | T2 | core | En pruebas | Mesa T2 (×4) | Sí | Sí | — | Fase 5B | Unitarias + banco 5B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Solo experiencia; no se la da ni se la quita a un jugador |
| `conduit_universal` | Conducto universal | T3 | energy (soft) | En pruebas | Mesa T3 (×4) | Sí | Sí | — | Fase 5B | Unitarias + banco 5B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Tubería, dos conductos y cable T3 en una pieza |
| `extractor` | Extractor | T1 | core | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 5A | Unitarias + banco 5A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 16 objetos cada 10 ticks |
| `inserter` | Insertador | T1 | core | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 5A | Unitarias + banco 5A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | No trabaja solo: recibe |
| `transfer_node` | Nodo de transferencia | T2 | core | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 5A | Unitarias + banco 5A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 64 objetos cada 10 ticks; saca y mete en el mismo cofre |
| `filter_basic` | Filtro básico | T1 | core | En pruebas | — | — | — | Sí | Fase 5A | Unitarias + banco 5A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | No es un objeto: son las 9 marcas del menú de cada extremo |
| `filter_advanced` | Filtro avanzado | T2 | core | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 5A | Unitarias + banco 5A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Tarjeta: 27 marcas con cantidad, nombre, encantamientos y desgaste |
| `distributor` | Distribuidor | T2 | core | En pruebas | — | — | — | Sí | Fase 5A | Unitarias + banco 5A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | No es un bloque: es el reparto por turnos o equilibrado del extractor y del nodo |
| `network_bridge` | Puente de red | T2 | core | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 5C | Unitarias + banco 5C (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 500 RE por tick; un sentido, se gira en su menú |
| `wireless_transmitter` | Transmisor inalámbrico | T4 | core | En pruebas | Mesa T4 | Sí | Sí | Sí | Fase 5C | Unitarias + banco 5C (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Hasta 8 receptores a 512 bloques; 10 000 RE por tick |
| `wireless_receiver` | Receptor inalámbrico | T4 | core | En pruebas | Mesa T4 | Sí | Sí | Sí | Fase 5C | Unitarias + banco 5C (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Recibe de varios; no elige nada |
| `dimensional_connector` | Conector dimensional | T5 | core | En pruebas | Mesa T4 | Sí | Sí | Sí | Fase 5C | Unitarias + banco 5C (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Solo entre mundos autorizados; 50 000 RE por tick |
| `flow_meter` | Medidor de flujo | T1 | core | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 5A | Unitarias + banco 5A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Enseña la red y lo movido en el último minuto; no se guarda |
| `valve` | Válvula | T2 | core_fluids | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 5B | Unitarias + banco 5B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Líquidos y experiencia; los objetos y la energía no la cruzan |
| `transport_switch` | Interruptor | T1 | core | En pruebas | Mesa T1 | Sí | Sí | — | Fase 5A | Unitarias + banco 5A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Sin menú: el clic lo abre o cierra y la señal lo invierte |
| `signal_cable` | Cable de señales de control | T2 | core | En pruebas | Mesa T2 (×4) | Sí | Sí | — | Fase 5C | Unitarias + banco 5C (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Encendida o apagada; sin menú, el medidor dice por dónde le llega |
| `indexer` | Indexador | T4 | core | En pruebas | Mesa T4 | Sí | Sí | Sí | Fase 5D | Unitarias + banco 5D (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Busca y saca de hasta 512 cofres de su red, también de los no cargados; sin energía |
| `network_config` | Configuración de redes (prioridad, round robin, equilibrada, listas, cantidad, componentes, redstone, canales, acceso, sentido) | — | core | En pruebas | — | — | — | Sí | Fase 5A | Unitarias + banco 5A (`QA.md`) | 26.1.2: banco con bots | Pospuesto | Prioridad, turnos, equilibrado, listas, cantidad, componentes, redstone, acceso y sentido. Sin canales (diseño, sección 2) |
| `transport_fx` | Efectos visuales del movimiento | — | core | En pruebas | — | — | — | — | Fase 5A | Unitarias + banco 5A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Destello en los extremos: 20 por tick como mucho y a 16 bloques |

## Almacenamiento

Plugin: RPGRoll-Utilities-Storage · 30 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `chest_iron` | Cofre de hierro | T1 | core | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 90 huecos, dos páginas |
| `chest_gold` | Cofre de oro | T2 | core | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 135 huecos |
| `chest_diamond` | Cofre de diamante | T3 | core | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 180 huecos |
| `chest_advanced` | Cofre avanzado | T4 | core | En pruebas | Mesa T4 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 270 huecos |
| `drawer_single` | Cajón individual | T1 | core | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 2 048 de un objeto |
| `drawer_multi` | Cajón múltiple | T2 | core | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Cuatro objetos, 1 024 de cada uno |
| `drawer_compacting` | Cajón compactador | T2 | core | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Un material en sus formas; 1 024 de la mayor |
| `drawer_controller` | Controlador de cajones | T2 | core | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Hasta 128 piezas pegadas, a 16 bloques |
| `barrel_mass` | Barril de almacenamiento masivo | T3 | core | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 65 536 de un objeto |
| `tank_fluid` | Tanque de fluidos (`tank_basic`, `tank_industrial`, `tank_advanced`) | T1–T3 | core_fluids | En pruebas | Mesas T1–T3 | Sí | Sí | Sí | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 16 000, 64 000 y 256 000 mB, en `blocks/` de la base. Con líquido se ve encendido, del mismo color sea cual sea |
| `tank_xp` | Tanque de experiencia | T2 | core | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 256 000 mB: 12 800 puntos |
| `trash_item` | Papelera de objetos | T1 | core | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Por la red solo borra lo marcado |
| `trash_fluid` | Papelera de fluidos | T1 | core_fluids | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Un líquido, hasta 1 000 mB por tick |
| `trash_energy` | Papelera de energía | T1 | energy | En pruebas | Mesa T1 | Sí | Sí | Sí | Fase 6A | Unitarias + banco 6A (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Lo que sobra de los generadores, hasta 10 000 RE por tick |
| `terminal_storage` | Terminal de almacenamiento | T3 | core | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Ve, saca y guarda en toda la red; lista de personas |
| `disk_drive` | Unidad de discos | T2 | energy | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Ocho discos; 8 RE por tick y 2 por disco |
| `disk_1k` | Disco 1K | T2 | disk_drive | En pruebas | Mesa T2 | Sí | Sí | No lleva | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Contenido en la base; el ítem lleva número y llave |
| `disk_4k` | Disco 4K | T2 | disk_drive | En pruebas | Mesa T2 | Sí | Sí | No lleva | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | — |
| `disk_16k` | Disco 16K | T3 | disk_drive | En pruebas | Mesa T3 | Sí | Sí | No lleva | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | — |
| `disk_64k` | Disco 64K | T3 | disk_drive | En pruebas | Mesa T3 | Sí | Sí | No lleva | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | — |
| `disk_256k` | Disco 256K | T4 | disk_drive | En pruebas | Mesa T4 | Sí | Sí | No lleva | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | — |
| `disk_1m` | Disco 1M | T4 | disk_drive | En pruebas | Mesa T4 | Sí | Sí | No lleva | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | — |
| `disk_4m` | Disco 4M | T5 | disk_drive | En pruebas | Mesa T5 | Sí | Sí | No lleva | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | — |
| `disk_16m` | Disco 16M | T5 | disk_drive | En pruebas | Mesa T5 | Sí | Sí | No lleva | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | — |
| `terminal_wireless` | Terminal inalámbrica | T3 | core | En pruebas | Mesa T3 | Sí | Sí | Sí | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | A 64 bloques de la terminal o de un transmisor |
| `range_transmitter` | Transmisor de alcance | T3 | core | En pruebas | Mesa T3 | Sí | Sí | No lleva | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | 64 bloques; no gasta energía |
| `storage_monitor` | Monitor de almacenamiento | T2 | core | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 6B | Unitarias + banco 6B (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Cantidad en la red y señal de redstone |
| `crafting_processor` | Procesador de fabricación | T4 | energy | En pruebas | Mesa T4 | Sí | Sí | Sí | Fase 6C | Unitarias + banco 6C (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Un pedido a la vez; con una mesa dentro hace también sus recetas |
| `autocrafting` | Autocrafteo (árbol, reservas, cancelación, ciclos, faltantes) | T4 | crafting_processor | En pruebas | No lleva | Sí | Sí | Sí | Fase 6C | Unitarias + banco 6C (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Sin patrones: la red ya sabe las recetas. Reparte entre las máquinas |
| `storage_gui` | GUI de almacenamiento (buscador, filtros, orden, páginas, depósito rápido, retiro, pedidos) | T3 | core_gui | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Búsqueda por chat o yunque |

## Agricultura

Plugin: RPGRoll-Utilities-Farming · 32 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `planter` | Sembradora | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Variante industrial (RE, tuberías); la Granja básica sigue en RPGRoll-Machines |
| `harvester` | Cosechadora | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Variante industrial (RE, tuberías); la Granja básica sigue en RPGRoll-Machines |
| `fertilizer_machine` | Fertilizadora | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `sprinkler` | Regador automático | T2 | core_fluids | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `tree_harvester` | Recolector de árboles | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Variante industrial; la Leñadora básica sigue en RPGRoll-Machines |
| `tree_planter` | Plantador de árboles | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `harvester_bamboo` | Recolector de bambú | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `harvester_sugarcane` | Recolector de caña | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `harvester_cactus` | Recolector de cactus | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `harvester_mushroom` | Recolector de hongos | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `greenhouse` | Invernadero (multibloque) | T3 | core_multiblock | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `hydroponic` | Cultivador hidropónico | T3 | core_fluids | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `breeder` | Criador automático | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Tope de animales por área |
| `animal_sorter` | Separador de animales | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `milker` | Ordeñador | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `shearer` | Esquilador | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `egg_collector` | Recolector de huevos | T1 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `composter_industrial` | Compostadora industrial | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `watering_can_basic` | Regadera básica | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `watering_can_reinforced` | Regadera reforzada | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `watering_can_advanced` | Regadera avanzada | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `hoe_area` | Azada de área | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `scythe` | Guadaña | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `fertilizer_custom` | Fertilizantes personalizados | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `seeds_special` | Semillas especiales | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `growth_upgrades` | Mejoras de crecimiento | T2 | core_upgrades | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `crop_ender_lily` | Cultivo tipo lirio de Ender (original) | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Crecimiento limitado; respeta protecciones |
| `crop_red_orchid` | Cultivo tipo orquídea roja (original) | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `crop_mineral` | Plantas minerales | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `crop_energy` | Plantas energéticas | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `crop_magic` | Plantas mágicas | T4 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `crop_biomass` | Plantas de biomasa | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |

## Mobs

Plugin: RPGRoll-Utilities-Mobs · 28 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `mob_grinder` | Triturador de mobs | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Lista negra por defecto (jefes, NPC, misión) |
| `mob_grinder_advanced` | Triturador avanzado | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `fan` | Ventilador | T1 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `item_vacuum` | Aspirador de objetos | T1 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `xp_vacuum` | Aspirador de experiencia | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `soul_collector` | Colector de almas | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `mob_spawner_machine` | Generador de mobs | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | No toca los spawners de RPGRoll-Machines |
| `mob_simulator` | Simulador de mobs | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Simulación autorizada; no es combate real |
| `creature_capturer` | Capturador de criaturas | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `mob_detector` | Detector de mobs | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `creature_sorter` | Clasificador de criaturas | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `mob_repulsor` | Repulsor de mobs | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `mob_attractor` | Atractor de mobs | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `xp_converter` | Convertidor de experiencia | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `xp_shower` | Ducha de experiencia | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `cursed_earth` | Tierra maldita | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Tope de spawns por chunk |
| `blessed_earth` | Tierra bendecida | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `fertile_earth` | Tierra fértil | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `torch_antispawn` | Antorcha antispawn | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `block_containment` | Bloque de contención | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `block_attraction` | Bloque de atracción | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `block_repulsion` | Bloque de repulsión | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `block_mob_ward` | Bloque de protección contra criaturas | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `lasso_golden` | Lazo dorado (equivalente) | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Solo criaturas pasivas autorizadas |
| `lasso_cursed` | Lazo maldito (equivalente) | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Solo hostiles autorizadas |
| `capture_capsule` | Cápsula de captura | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | UUID; criatura borrada tras confirmar en base |
| `soul_container` | Contenedor de almas | T4 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `mythic_integration` | Integración MythicMobs (ids, drops, granjas, jefes en investigación) | — | MythicMobs (soft) | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |

## Herramientas

Plugin: RPGRoll-Utilities-Tools · 52 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `hammer_3x3` | Martillo 3x3 | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Respeta protecciones por bloque |
| `hammer_5x5` | Martillo 5x5 | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `hammer_7x7` | Martillo 7x7 | T4 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `excavator_area` | Excavadora de área | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `drill_energy` | Taladro energético | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `drill_advanced` | Taladro avanzado | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `pickaxe_modes` | Pico configurable por modos | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ore_scanner` | Escáner de minerales | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `resource_detector` | Detector de recursos | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `vein_miner` | Herramienta de minería de vetas | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Tope de bloques por uso |
| `wand_building` | Varita de construcción | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `wand_exchange` | Varita de intercambio de bloques | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `wand_demolition` | Varita de demolición | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `wand_fill` | Varita de relleno | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `wand_light` | Varita de iluminación | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `angel_block` | Bloque angelical | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `tool_rotation` | Herramienta de rotación | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | No rota portadores de otros plugins |
| `tool_config` | Herramienta de configuración | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `tool_config_copy` | Copiado de configuraciones | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `area_meter` | Medidor de áreas | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ring_flight` | Anillo de vuelo | T5 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Permiso, mundo, región, modo y anticheat |
| `ring_speed` | Anillo de velocidad | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ring_jump` | Anillo de salto | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ring_water_breathing` | Anillo de respiración acuática | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ring_fire_resistance` | Anillo de resistencia al fuego | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ring_night_vision` | Anillo de visión nocturna | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ring_regeneration` | Anillo de regeneración | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ring_magnet` | Anillo de imán | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ring_slow_fall` | Anillo de caída lenta | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ring_teleport` | Anillo de teletransportación | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ring_feeding` | Anillo de alimentación | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `artifact_mobility` | Artefacto de movilidad | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `artifact_protection` | Artefacto de protección | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `artifact_xp` | Artefacto de experiencia | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `magnet_item` | Imán de objetos | T1 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `magnet_advanced` | Imán avanzado | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `backpack_portable` | Mochila portátil | T1 | core | Bloqueado | — | — | — | — | — | — | Sin verificar | Pospuesto | Cubierta por las mochilas de RPGRoll-Extras (Sack, 2026-11-25) |
| `backpack_energy` | Mochila energética | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `xp_container` | Contenedor de experiencia | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Valor firmado |
| `battery_tool` | Batería portátil (herramienta) | T1 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Igual que battery_portable de Energy: un solo ítem |
| `charger_portable` | Cargador portátil | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `wrench_industrial` | Llave inglesa industrial | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `machine_analyzer` | Analizador de máquinas | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `multitool` | Multiherramienta | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `axe_feeding` | Hacha de alimentación | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `tree_feller` | Herramienta de tala de árboles | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Tope de bloques por uso |
| `teleport_device` | Dispositivo de teletransportación | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `terminal_portable` | Terminal portátil | T4 | storage (soft) | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `material_bag` | Bolsa de materiales | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `fluid_container_portable` | Contenedor portátil de fluidos | T2 | core_fluids | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `silencer_personal` | Silenciador personal | T3 | core | Bloqueado | — | — | — | — | — | — | Sin verificar | Pospuesto | Viabilidad por verificar (paquetes) |
| `modular_tools` | Herramientas modulares (cabezal, mango, núcleo, refuerzo, cristal, modificador) | T2 | station_modular_tools | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Sin chocar con stats de RPGRoll-Items |

## Mundo

Plugin: RPGRoll-Utilities-World · 25 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `quarry_physical` | Quarry física | T2 | energy | Bloqueado | — | — | — | — | — | — | Sin verificar | Pospuesto | Cubierta por la Cantera de RPGRoll-Machines, que podrá consumir RE (Sack, 2026-11-25) |
| `quarry_advanced` | Quarry avanzada | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `quarry_quantum` | Quarry cuántica (tablas, no minería real) | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Se presenta como simulación |
| `quarry_dimensional` | Quarry dimensional | T5 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `elevator` | Elevador | T1 | core | Bloqueado | — | — | — | — | — | — | Sin verificar | Pospuesto | Cubierto por el elevador de RPGRoll-Extras (Sack, 2026-11-25) |
| `elevator_advanced` | Elevador avanzado | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `teleporter` | Teletransportador | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `teleport_anchor` | Ancla de teletransportación | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `chunk_loader` | Cargador de chunks | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Política estricta; apagado por TPS bajo |
| `block_antispawn` | Bloque antispawn | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `illuminator_auto` | Iluminador automático | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `light_invisible` | Bloque de luz invisible | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `sponge_industrial` | Esponja industrial | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `pump_fluid` | Bomba de fluidos (`pump`) | T2 | core_fluids | En pruebas | Mesa T2 | Sí | Sí | Sí | Fase 4B-2 | Unitarias + banco 4B-2 (`QA.md`) | 26.1.2: banco con bots; 26.3: cliente | Pospuesto | Quita fuentes reales de agua y lava. Solo con su dueño conectado y donde él podría romper |
| `pump_drain` | Bomba de drenaje | T3 | core_fluids | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `region_scanner` | Escáner de regiones | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `env_detector` | Detector ambiental | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `sensor_player` | Sensor de jugadores | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `sensor_entity` | Sensor de entidades | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `sensor_inventory` | Sensor de inventario | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `sensor_energy` | Sensor de energía | T2 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `redstone_controller` | Controlador de redstone | T2 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `silencer_area` | Silenciador de área | T3 | core | Bloqueado | — | — | — | — | — | — | Sin verificar | Pospuesto | Viabilidad por verificar (paquetes) |
| `block_trash` | Bloque de basura | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `deco_functional` | Bloques decorativos funcionales | T1 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |

## Arcane (la «RPGRoll Magic» del prompt)

Plugin: RPGRoll-Utilities-Arcane · 20 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `altar_magic` | Altar mágico | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `gen_arcane_device` | Generador arcano | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `flower_energy` | Flores energéticas | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `essence_collector` | Colector de esencia | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `arcane_reservoir` | Depósito arcano | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `arcane_emitter` | Emisor de energía mágica | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `arcane_receiver` | Receptor arcano | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `crystal_storage` | Cristal de almacenamiento | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `infuser` | Infusor | T3 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Solapa de nombre con el Infusor de RPGRoll-Enchantments: renombrar |
| `enchanter_arcane` | Encantador arcano | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `ritual_table` | Mesa de rituales | T4 | core_multiblock | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `pedestal` | Pedestal mágico | T3 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `catalyst_block` | Catalizador (bloque) | T4 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `artifact_fabricator` | Fabricador de artefactos | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `arcane_transmitter` | Transmisor de energía arcana | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `portal_magic` | Portal mágico | T5 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Solo destinos autorizados |
| `dimensional_stabilizer` | Estabilizador dimensional | T5 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `essence_extractor` | Extractor de esencia | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `soul_refiner` | Refinador de almas | T5 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `rituals` | Rituales multibloque (requisitos, duración, consumo, efectos, cancelación) | T4 | core_multiblock | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | Tope de partículas |

## Transmutación

Plugin: RPGRoll-Utilities-Transmutation · 11 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `transmutation_stone` | Piedra de transmutación | T4 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `transmutation_table` | Mesa de transmutación | T4 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `condenser` | Condensador de recursos | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `condenser_advanced` | Condensador avanzado | T5 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `equivalence_collector` | Colector de equivalencia | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `rv_storage` | Almacenamiento de RV | T4 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `transmutation_catalyst` | Catalizador de transmutación | T5 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `transmutation_terminal` | Terminal portátil de transmutación | T5 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `material_converter` | Convertidor de materiales | T4 | energy | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `transmutation_stabilizer` | Estabilizador de transmutación | T5 | core | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |
| `rv_values` | Valores RV, impuestos, límites, auditoría y detector de ciclos | — | core_audit | Pendiente | — | — | — | — | — | — | Sin verificar | Pospuesto | — |

## Comandos

Plugin: RPGRoll-Utilities · 2 elementos

| ID | Nombre | Nivel | Depende de | Estado | Receta | Modelo | Textura | GUI | Impl. | Pruebas | Java | Bedrock | Limitaciones |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `cmd_player` | /rpgu help, menu, guide, recipes, research, machines, networks, energy, storage, transmutation, settings, status, trust, untrust | — | core | En desarrollo | — | — | — | — | Fases 1–3 (parcial) | Banco T13, T12 y F3 | 26.1.2: banco con bots; 26.3: RCON y cliente | Pospuesto | Hechos: menu, recipes, status, trust y untrust. Los demás llegan con sus fases |
| `cmd_admin` | /rpgu admin, reload, give, inspect, debug, performance, integrations, modules, validate, backup, restore, network inspect, machine list/remove, research unlock/reset, energy set/add, transmutation setvalue, recipe validate, audit | — | core | En desarrollo | — | — | — | — | Fases 1–3 (parcial) | Banco T13, T12 y F3 | 26.1.2: banco con bots; 26.3: RCON y cliente | Pospuesto | Hechos: admin, reload, give, inspect, debug, performance, modules, integrations, validate, recipe validate, backup, restore, machine, audit, energy set/add y network inspect. Faltan research y transmutation. restore y remove con confirmación |
