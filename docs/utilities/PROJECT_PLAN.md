# RPGRoll Utilities — Plan del proyecto

Estado: fases 1–3 cerradas y en main; fase 4 en curso, por partes (2026-12-02). Diseño:
`docs/superpowers/specs/2026-11-25-rpgroll-utilities-design.md`.

## Reglas de trabajo

- Una fase no empieza sin cerrar la anterior. Cerrar una fase exige:
  - pruebas en verde;
  - compilación (con el OK de Sack antes de compilar);
  - prueba en el banco Docker con bots;
  - FEATURES.md, DEVELOPMENT_STATUS.md y CHANGELOG.md al día.
- Cada fase se baja a uno o más planes en `docs/superpowers/plans/` y se ejecuta tarea por tarea,
  con revisión.
- Nada de TODO vacíos, resultados simulados ni éxitos falsos. Lo que no se probó se marca como no probado.
- Commits, push, tienda y despliegue en main: solo con permiso explícito de Sack.
- Solo Java hasta que Sack pida Bedrock.

## Banco de pruebas

- Paper 26.3 (build 262) y Paper 26.1.2 (build 74) en Docker, con Java 25.
- Mismo patrón que `structures-qa`: bots de mineflayer, `qa.js` y base en un volumen de Docker. No
  usar el montaje de Windows para la base, porque SQLite en WAL se lee mal a través de él.
- Plugins de prueba: Vault + EssentialsX economía, LuckPerms, WorldGuard, GriefPrevention,
  PlaceholderAPI y SackResourcePack. MythicMobs solo en la fase 8.
- Pruebas de carga: el hardware se anota en cada informe (CPU, RAM, versión de Java y flags).

## Fases

| # | Fase | Contenido | Criterios de aceptación |
|---|---|---|---|
| 0 | Auditoría y planificación | Diseño, los 8 documentos y el catálogo maestro | Sack aprueba el diseño. FEATURES.md lista todo el prompt con su estado. |
| 1 | Núcleo | Módulo `utilities`: registros, `DeviceService` (portador + display), base de datos y migraciones, diario, planificador, GUI base, permisos, `/rpgu` con admin, `Things`, licencia, API y eventos | Poner, romper, recargar y reiniciar un dispositivo de prueba sin perder estado. Apagado brusco a mitad de una rotura: la reconciliación lo deja coherente. Pistones, explosiones y tolvas no lo mueven ni lo duplican. Pruebas unitarias de aritmética saturada, migraciones y diario. |
| 2 | Energía y materiales | Paquetes `energy` (generadores de carbón, solar, lava y biomasa; baterías T1–T3; cable; medidor; cargador) y `materials` (polvos, placas, engranajes, circuitos, carcasas, aleaciones y bloques comprimidos) del plugin base | Una red de 200 cables reparte bien por prioridad y round robin. Romper un cable a la mitad parte la red en dos sin recalcular el resto. La energía persiste tras reiniciar. Comprimir y descomprimir es exacto, sin pérdida ni ganancia. |
| 3 | Recetas y estaciones | `RecipeRegistry` completo, mesas T1–T3, visor básico y `RecipeSource` para RPGRoll-Recipes | Cada ítem de las fases 1–3 tiene receta o un método documentado. El visor muestra cómo se hace y para qué sirve. RPGRoll-Recipes las lista. |
| 4 | Máquinas | `utilities-machines`: trituradora, horno eléctrico, fundidora, compactadora, lavadora, prensa, y después el resto del catálogo. Mejoras y caras configurables | 100 máquinas procesando a la vez con MSPT medido. Una mejora de velocidad sube el consumo según la tabla. No hay multiplicadores ilimitados. |
| 5 | Transporte | `utilities-transport`: tubería, extractor, insertador, filtros, distribuidor, conducto de fluidos y universal | 1000 nodos sin reconstruir la red en cada tick. Ningún ítem aparece ni desaparece en una prueba de 10 000 transferencias con reinicio a mitad. |
| 6 | Almacenamiento | `utilities-storage`: cofres mejorables, cajones, tanque de experiencia, papeleras, discos, terminales y pedidos | El pedido de 64 procesadores avanzados se resuelve de forma recursiva. Dos pedidos simultáneos no consumen los mismos materiales. Una receta circular se detecta. Los discos conservan componentes, encantamientos y PDC. |
| 7 | Progresión | Árbol de investigación, estación, desbloqueos y ámbitos (jugador, equipo con Guilds, global) | Investigación con todos los tipos de requisito. Apagar la progresión desbloquea todo. |
| 8 | Agricultura y mobs | `utilities-farming` y `utilities-mobs`, con captura y MythicMobs | Un jefe y un mob de misión no se pueden capturar ni automatizar sin permiso del admin. Una captura no duplica la criatura con un reinicio a mitad. |
| 9 | Herramientas y mundo | `utilities-tools` y `utilities-world`: martillos, varitas, anillos, quarries avanzada, cuántica y dimensional, elevadores avanzados, teletransportadores y cargadores de chunks | El martillo y las quarries respetan WorldGuard, GriefPrevention y `MachineBreakEvent`. Los cargadores se apagan con TPS bajo y respetan el tope por jugador. |
| 10 | Arcane | `utilities-arcane`: altar, rituales, infusor, generador arcano y pedestales | Los rituales se cancelan bien al romper una pieza. Las partículas no pasan del tope configurado. |
| 11 | Transmutación | `utilities-transmutation`: valores RV, mesa, condensadores y auditoría económica | El detector de ciclos no encuentra ningún bucle con RV positivo entre todas las recetas instaladas. Se cumplen el límite diario y el impuesto. |
| 12 | Integraciones | RPGRoll-Structures (cuando publique su API), ItemsAdder, Oraxen, Nexo, MythicMobs, RPGRoll-Quests, PlaceholderAPI y crates | Cada integración se prueba con el plugin real instalado y sin él. |
| 13 | Pulido visual | Modelos definitivos, estados por máquina, fondos de todos los menús y capturas | Revisión en el cliente real de Sack. |
| 14 | Optimización y lanzamiento | Carga de 100/500/1000/5000 máquinas, revisión de seguridad, balance, docs (RPGRollDocs), fichas de tienda | Informe de rendimiento con cifras reales. Sack aprueba precios y publicación. |

### Partes de la fase 4 (Sack, 2026-12-02)

El catálogo de Machines tiene 41 máquinas. Se hace en cinco partes, cada una con su plan, sus pruebas y su banco. **La
primera venta espera a que estén las cinco.**

| Parte | Máquinas | Contenido |
|---|---:|---|
| 4A | 5 | Motor de las máquinas, mejoras, caras y paso de ítems entre máquinas pegadas. Horno eléctrico, trituradora, fundidora, compactadora y prensa. Plan: `docs/superpowers/plans/2026-12-02-utilities-fase4a-maquinas.md` |
| 4B | 8 | Fluidos (`core_fluids`) y las máquinas que los piden, con la lavadora y las salidas con probabilidad. Planes: `docs/superpowers/plans/2026-12-03-utilities-fase4b1-bloques-yaml.md` y `docs/superpowers/plans/2026-12-03-utilities-fase4b2-fluidos.md` |
| 4C | 9 | El resto de máquinas de recetas, y los niveles T4 y T5. Planes: `docs/superpowers/plans/2026-12-12-utilities-fase4c1-niveles.md` y `docs/superpowers/plans/2026-12-24-utilities-fase4c2-maquinas.md` |
| 4D | 15 | Las que tocan el mundo, los ítems sueltos o las entidades, en dos partes: siete que trabajan por dentro y ocho que tocan el mundo. Diseño: `docs/superpowers/specs/2026-12-24-utilities-fase4d-design.md`. Plan de la primera: `docs/superpowers/plans/2026-12-24-utilities-fase4d1-interiores.md` |
| 4E | 4 | Multibloques (diseño y plan: `2026-12-25-utilities-fase4e-multibloques`) |

Las máquinas se pasan ítems pegadas (4A) y, desde la fase 5, también por tuberías, con las mismas caras. Cofres y tolvas
vanilla, no. Las mejoras son de velocidad, eficiencia y paralelo, de un solo nivel; las otras diez quedan aplazadas.

El arte básico (modelo, textura, fondo de menú) se hace junto con cada pieza en su fase. La fase 13 es
el pulido global.

### Partes de la fase 5 (Sack, 2026-12-25)

Diseño: `docs/superpowers/specs/2026-12-25-utilities-fase5-transporte-design.md`. **Transport sale a la venta cuando estén las cuatro.**

| Parte | Contenido |
|---|---|
| 5A | Objetos: tubería, extractor, insertador, nodo, filtros, interruptor y medidor. Plan: `docs/superpowers/plans/2026-12-26-utilities-fase5a-objetos.md` |
| 5B | Fluidos y experiencia: conducto de fluidos, de experiencia y universal, y válvula. Diseño: `docs/superpowers/specs/2026-12-26-utilities-fase5b-fluidos-design.md`. Plan: `docs/superpowers/plans/2026-12-26-utilities-fase5b-fluidos.md` |
| 5C | Lejos y señales: transmisor y receptor inalámbricos, conector dimensional, puente de red y cable de señales. Diseño: `docs/superpowers/specs/2026-12-26-utilities-fase5c-enlaces-design.md`. Plan: `docs/superpowers/plans/2026-12-26-utilities-fase5c-enlaces.md` |
| 5D | Indexador: una máquina unida por tuberías a los cofres, que busca un objeto y lo saca, también de los no cargados. Pedido por Sack el 2026-12-26; diseño en `docs/superpowers/specs/2026-12-26-utilities-fase5d-indexador-design.md`. Plan: `docs/superpowers/plans/2026-12-26-utilities-fase5d-indexador.md` |

### Partes de la fase 6 (Sack, 2026-12-28)

Diseño: `docs/superpowers/specs/2026-12-28-utilities-fase6-almacenamiento-design.md`. **Storage sale a la venta cuando estén las tres.**

| Parte | Contenido |
|---|---|
| 6A | Almacenes: cofres, cajones, barril, controlador, tanque de experiencia y papeleras. Plan: `docs/superpowers/plans/2026-12-28-utilities-fase6a-almacenes.md` |
| 6B | Discos: unidad, ocho discos, terminal, terminal inalámbrica, transmisor de alcance y monitor. Plan: `docs/superpowers/plans/2026-12-28-utilities-fase6b-discos-terminal.md` |
| 6C | Pedidos: la red fabrica sola, también con las máquinas. Diseño: `docs/superpowers/specs/2026-12-29-utilities-fase6c-pedidos-design.md`. Plan: `docs/superpowers/plans/2026-12-29-utilities-fase6c-pedidos.md` |

## Publicación por tandas (Sack, 2026-11-25)

| Tanda | Tras la fase | Productos | Estado en la tienda |
|---|---|---|---|
| 1 | 4 (al acabar 4E, con las 41 máquinas) | RPGRoll-Utilities (base) + RPGRoll-Utilities-Machines | Acceso anticipado |
| 2 | 5 | Transport | Acceso anticipado (2026-12-27) |
| 3 | 6 | Storage | Acceso anticipado (2026-12-30) |
| 4 | 8 | Farming, Mobs | — |
| 5 | 9 | Tools, World (+ versión de RPGRoll-Machines con el gancho de RE) | — |
| 6 | 10 | Arcane | — |
| 7 | 11 | Transmutation | — |
| Final | 14 | Fuera del acceso anticipado; revisión de precios | — |

Cada tanda lleva:
- jar con licencia;
- ficha en la tienda;
- página en RPGRollDocs;
- notas de versión;
- prueba en el banco.

Tienda, precio y despliegue en main se piden a Sack en cada tanda.

## Entregables (mapa del prompt)

| Entregable | Dónde |
|---|---|
| Código fuente, proyecto Gradle | `E:\Dev\RPGRoll\utilities*` |
| JAR del núcleo y de cada expansión | Al cerrar cada fase, con el OK de Sack |
| Modelos editables, texturas, pack Java | `utilities*/models/*.py` (minecraft-models) → `src/main/resources/resourcepack/` |
| YAML, recetas, investigaciones | `utilities*/src/main/resources/` |
| Catálogo de objetos y máquinas | `docs/utilities/FEATURES.md` |
| Instalación, admin, guía de jugador, API | RPGRollDocs (`/utilities`) + guía en el juego (`/rpgu guide`) |
| Pruebas automatizadas y resultados de rendimiento | `utilities*/src/test`, `docs/utilities/perf/` |
| Matriz de compatibilidad | `docs/utilities/COMPATIBILITY.md` |
| Limitaciones | FEATURES.md (columna) + COMPATIBILITY.md |
| Historial y guía de actualización | `docs/utilities/CHANGELOG.md` |
| Guía de recuperación de datos | `docs/utilities/SECURITY.md` §Recuperación |
| Servidor de pruebas reproducible | `docs/utilities/QA.md` (se crea en la fase 1) |
| Recursos Bedrock | Pospuesto por decisión de Sack (2026-11-25) |
