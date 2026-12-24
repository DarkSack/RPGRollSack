# RPGRoll Utilities · Fase 4C-1 (niveles 4 y 5 en la base) — plan de implementación

> **Para agentes:** SUB-SKILL OBLIGATORIA: superpowers:subagent-driven-development (recomendada) o superpowers:executing-plans. Los pasos usan casillas (`- [ ]`).

**Objetivo:** que la base admita los niveles 4 y 5 y traiga lo que la 4C-2 necesita debajo: dos cables, dos acumuladores, la mesa cuántica (T4) y 14 materiales nuevos, con su arte. Un servidor que actualiza no pierde nada.

**Arquitectura:**
- El tope de nivel pasa de 1–3 a 1–5 en todos los cargadores. Las recetas de mesa admiten 1–4: no hay mesa T5.
- `EnergyConfig` pasa de 3 a 5 niveles por defecto. Un `energy.yml` sin `tiers.4` ni `tiers.5` usa esos valores y no avisa.
- La mesa cuántica es la cuarta mesa: entra en `BlockFile.TABLES` y en `TableType.id`. Como las otras, no se copia ni se quita, y si falta su archivo se usa la del jar.
- Los cuatro dispositivos y los 14 materiales nuevos existen con nombre y arte, pero sin receta: en la 4C-1 solo se dan con `/rpgu give`. La única receta nueva es la de la mesa cuántica.

**Tecnologías:** Paper API 26.1.1, Java 25, JUnit 5 + Mockito. Arte con la skill minecraft-models.

**Spec:** `docs/superpowers/specs/2026-12-12-utilities-fase4c-design.md`, secciones 5.1, 5.2, 5.3, 5.6 (parte 4C-1), 5.7 (parte 4C-1), 5.8 y 5.9. La recicladora (5.5), las nueve máquinas (5.4) y todas las demás recetas nuevas son de la 4C-2.

**Decisiones mías para este plan (Sack puede cambiarlas al revisarlo):**
1. **Receta de la mesa cuántica:** `{tier: 3, ingredients: {casing_advanced: 2, processor_advanced: 2, crystal_energy: 4, alloy_ender: 4}}`. Sigue el patrón de la mesa avanzada (dos de cada pieza grande).
2. **Cifras de los dispositivos nuevos:** ninguna en su archivo. Los cables y los acumuladores toman las de su nivel en `energy.yml`, como hoy `accumulator_industrial`: T4 = 10 000 000 RE y 10 000 RE/t; T5 = 100 000 000 RE y 50 000 RE/t.
3. **Arte en un guion nuevo**, `utilities/art/fase4c/base.py`, que solo copia al pack sus propios archivos. No hay que volver a correr `fase2/construir.py`, que borra el pack entero.
4. **Respaldos de arte:** una batería T4 o T5 sin modelo propio usa `accumulator_quantum` o `accumulator_stabilized`; un cable usa `energy_cable_t<n>`, como hoy; una mesa usa la de su nivel.
5. **Textos «1 a 3»:** pasan a «1 a 5» en los mensajes de validación (es, en y pt_BR) y en las cabeceras de los YAML de serie de `utilities` y `utilities-machines`. En las recetas de mesa pasan a «1 a 4». Un archivo ya instalado conserva su cabecera: no se toca.

## Restricciones globales

- Siguen vigentes las de las fases 1–4B y las de los dispositivos en YAML:
  - paquete `com.sack.rpgroll.utilities`; namespace `rpgroll_utilities`;
  - `SafeMath` y `long` para RE y mB;
  - nada de SQL en el hilo principal, ninguna tarea por dispositivo;
  - textos en `lang/es.yml`, `en.yml` y `pt_BR.yml`; los nombres de los bloques, en su YAML;
  - no tocar `common/`, `recipes/` ni `machines/`.
- En `…utilities.api` solo se añade. Abrir `MachineSpec` a niveles 1–5 se acepta como compatible (spec §3).
- Sin tablas ni migraciones nuevas.
- Las cifras de T1–T3 no cambian.
- `utilities-machines` importa solo `…utilities.api`, la Lib y su licencia.
- **Antes de cualquier `gradlew build`, `jar` o `shadowJar`, preguntar a Sack.**
  - Sí se puede correr: `./gradlew :utilities:test :utilities-machines:test :recipes:test --offline`.
- **Worktree:** `E:\Dev\scratchpad\rpgroll-utilities-4c`, con HEAD separado.
  - Antes de la Tarea 1, llevarlo al `main` del momento: `git -C E:\Dev\RPGRoll rev-parse main` y luego `git checkout --detach <sha>`. El documento de diseño y este plan, sin commit, se conservan.
  - Sin commits salvo que Sack los autorice: cada tarea acaba con una instantánea de árbol (`git stash create` → registrar el sha en el ledger; nunca `git stash` a secas).
  - Varias sesiones commitean en `main`. Al integrar: `set -e`, sin pipes, y comprobar que `main` y `github/main` están donde se espera antes de hacer push.
- **Banco:** uno nuevo, `utilities-qa-4c1`. No se tocan ni se borran los bancos ni los volúmenes de otros. Se para con `stop` por RCON, no con `docker stop`.
- El cliente de Minecraft de Sack, solo con su permiso.
- Nada de PlugMan ni descargas sin permiso.

## Foco de revisión

1. **Un servidor de antes con `energy.yml` sin `tiers.4` ni `tiers.5`.** Arranca sin problemas en `problems()`, y `tier(4)` y `tier(5)` dan las cifras de BALANCE. (Tarea 1: `oldFileWithoutTiers4And5UsesTheDefaults`.)
2. **Un servidor de antes sin `blocks/station_quantum.yml`.** Usa la mesa cuántica del jar y avisa, como con las otras tres. Si el archivo está roto o tiene `enabled: false`, lo mismo. (Tarea 3: `missingQuantumTableComesFromTheJar`.)
3. **Un `recipes.yml` de antes sin `energy.4`.** Una receta de mesa T4 sin `energy` cuesta 100 000 RE, sin aviso. Una receta de mesa con `tier: 5` se omite con el motivo `tier`. (Tarea 2: `tier4TableRecipeUsesTheDefaultEnergy` y `tier5TableRecipeIsSkipped`.)
4. **Una batería T4 o T5 de un archivo del dueño, sin modelo propio.** Se ve como el acumulador de su nivel, no como el industrial. (Tarea 3: `genericLookOfTiers4And5`.)
5. **Niveles 0 y 6.** Se rechazan en bloques, materiales, recetas de mesa, `EnergyConfig.tier` y `MachineSpec`, cada uno con su motivo de siempre. (Tarea 1: `tiersZeroAndSixAreRejected` en cada prueba de cargador.)

## Mapa de archivos

```
utilities/src/main/java/com/sack/rpgroll/utilities/
  (se modifican) energy/EnergyConfig, api/MachineSpec, block/{BlockFile,BlockLook}, materials/MaterialsConfig,
  recipe/{RecipesConfig,TableType}
utilities/src/main/resources/
  energy.yml, recipes.yml, materials.yml, lang/{es,en,pt_BR}.yml, blocks/*.yml (cabeceras),
  blocks/{energy_cable_t4,energy_cable_t5,accumulator_quantum,accumulator_stabilized,station_quantum}.yml (nuevos),
  resourcepack/assets/rpgroll_utilities/… (arte nuevo)
utilities/art/fase4c/base.py (nuevo)
utilities-machines/src/main/resources/blocks/*.yml (solo cabeceras)
docs/utilities/{BALANCE,FEATURES,CHANGELOG,DEVELOPMENT_STATUS,QA}.md
```

---

### Task 1: Niveles 1–5 en energía, bloques, materiales y `MachineSpec`

**Archivos:**
- Modificar: `energy/EnergyConfig.java` (`DEFAULT_TIERS` y la lista de secciones), `resources/energy.yml`, `block/BlockFile.java:60`, `materials/MaterialsConfig.java:32`, `api/MachineSpec.java:9,25`, `resources/lang/*.yml` (`blocks.tier`, línea 233), `resources/materials.yml:1`, cabeceras `tier` de `utilities/src/main/resources/blocks/*.yml` y `utilities-machines/src/main/resources/blocks/*.yml`.
- Pruebas: `energy/EnergyConfigTest`, `block/BlockFileTest`, `materials/MaterialsTest`, y una nueva `api/MachineSpecTest`.

**Interfaces:**
- Produce: `EnergyConfig.tier(int)` válido para 1..5, `EnergyConfig.DEFAULTS.tier(4) == new Tier(10_000_000, 10_000, 16_000)` y `tier(5) == new Tier(100_000_000, 50_000, 64_000)`. `BlockFile.parse` y `MaterialsConfig.load` aceptan `tier` 1..5. `MachineSpec` acepta 1..5.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `EnergyConfigTest.bundledFileMatchesTheBalanceTable`: añadir `assertEquals(new Tier(10_000_000, 10_000, 16_000), c.tier(4))`, `assertEquals(new Tier(100_000_000, 50_000, 64_000), c.tier(5))` y `assertEquals(EnergyConfig.DEFAULTS.tier(5), c.tier(5))`.
  - `EnergyConfigTest.oldFileWithoutTiers4And5UsesTheDefaults`: un YAML con solo `tiers.1..3` → `problems()` vacío y `tier(4)`, `tier(5)` iguales a los de `DEFAULTS`.
  - `EnergyConfigTest.tiersZeroAndSixAreRejected`: `tier(0)` y `tier(6)` lanzan `IllegalArgumentException`. Y `tiers: {4: 7}` (no es sección) va a `problems()` como `tiers.4`.
  - `BlockFileTest.tiersFourAndFiveAreValid` (un `battery` con `tier: 4` y otro con `tier: 5` dan `BlockDef`) y `tiersZeroAndSixAreRejected` (motivo `tier`).
  - `MaterialsTest.tiersFourAndFiveAreValid` y `tiersZeroAndSixAreRejected` (van a `problems()` como `materials.<id>`).
  - `MachineSpecTest.tiersOneToFiveAreValid` y `tiersZeroAndSixAreRejected`. Construir con el constructor de 4B que use `ItemPusherTest` o `MachineMenuFixture`.
- [ ] **Paso 2: ver que fallan** con `./gradlew :utilities:test --offline --tests "*EnergyConfigTest" --tests "*BlockFileTest" --tests "*MaterialsTest" --tests "*MachineSpecTest"`.
- [ ] **Paso 3: implementar.**
  - `DEFAULT_TIERS` gana `new Tier(10_000_000, 10_000, 16_000)` y `new Tier(100_000_000, 50_000, 64_000)`. La lista de secciones comprobadas gana `tiers.4` y `tiers.5`.
  - `energy.yml` gana `tiers.4` y `tiers.5` con esas cifras.
  - Topes `<= 3` → `<= 5` en `BlockFile`, `MaterialsConfig` y `MachineSpec`; los javadoc «1..3» / «1 a 3» → «1 a 5».
  - Textos: `blocks.tier` en los tres idiomas dice «de 1 a 5»; `materials.yml:1` dice «(1 a 5)»; las cabeceras `tier  1 a 3` de los YAML de serie de los dos módulos dicen `1 a 5`. Las cabeceras de las mesas (`1, 2 o 3`) se cambian en la Tarea 3.
- [ ] **Paso 4: ver que pasan, y la suite entera** (`./gradlew :utilities:test :utilities-machines:test :recipes:test --offline`). Instantánea de árbol.

### Task 2: Recetas de mesa T4

**Archivos:**
- Modificar: `recipe/RecipesConfig.java` (`DEFAULT_ENERGY:71`, bucle de `defaults:167`, `tableRecipe:217`), `resources/recipes.yml` (cabecera y `energy`), `resources/lang/*.yml` (`recipes.tier`, línea 215).
- Pruebas: `recipe/RecipesConfigTest`.

**Interfaces:**
- Consume: `EnergyConfig.tier(4)` de la Tarea 1 (la capacidad de la mesa T4 es 10 000 000).
- Produce: recetas de mesa con `tier` 1..4. `energy.4` por defecto = 100 000.

- [ ] **Paso 1: escribir las pruebas que fallan** en `RecipesConfigTest`, con una capacidad de mesa de prueba que dé 10 000 000 para el nivel 4:
  - `tier4TableRecipeUsesTheDefaultEnergy`: una receta `{tier: 4, ingredients: {…}}` sin `energy` y sin `energy.4` en el archivo → aceptada con `energy() == 100_000` y `tier() == 4`.
  - `energy4IsRead`: con `energy: {4: 250000}` → 250 000; con `energy: {4: -1}` → problema `energy.4` con motivo `energy` y se queda 100 000.
  - `tier5TableRecipeIsSkipped`: `{tier: 5, …}` → problema con motivo `tier`. Lo mismo con `tier: 0`.
  - `bundledRecipesFileIsValid` (o la que ya cargue `recipes.yml` de serie): sigue sin problemas y trae `energy.4: 100000`.
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: implementar.**
  - `DEFAULT_ENERGY = {0, 0, 1000, 10000, 100000}`.
  - El bucle de `defaults` lee `energy.2` a `energy.4`.
  - `tableRecipe` admite `tier` de 1 a 4.
  - `recipes.yml`: `energy` gana `4: 100000`. La cabecera dice «tier 1 a 4», explica que no hay mesa T5 y que `energy.2` a `energy.4` son los RE por defecto.
  - `recipes.tier` en los tres idiomas dice «de 1 a 4».
- [ ] **Paso 4: ver que pasan, y la suite entera.** Instantánea de árbol.

### Task 3: Los cinco dispositivos nuevos y la mesa cuántica

**Archivos:**
- Crear: `utilities/src/main/resources/blocks/{energy_cable_t4,energy_cable_t5,accumulator_quantum,accumulator_stabilized,station_quantum}.yml`.
- Modificar: `block/BlockFile.java:26` (`TABLES`), `recipe/TableType.java` (`id` y javadoc «T1-T3»), `block/BlockLook.java` (`generic`), cabeceras de `station_tech_basic.yml`, `station_industrial.yml` y `station_advanced.yml`, `resources/lang/*.yml` (`blocks.id`, línea 231).
- Pruebas: `block/BaseBlocksTest`, `block/BlockRegistryTest`, `recipe/TableTypeTest`, y una prueba de `BlockLook` (en `BlockRegistryTest` o una nueva `block/BlockLookTest`).

**Interfaces:**
- Consume: los niveles 4 y 5 de la Tarea 1; las recetas de mesa T4 de la Tarea 2.
- Produce: `TableType.id(4) == "station_quantum"`; `BlockFile.TABLES` con `station_quantum` → 4; `BlockLook.generic("battery", 4, false).model() == "rpgroll_utilities:accumulator_quantum"` y nivel 5 → `accumulator_stabilized`.

- [ ] **Paso 1: escribir las pruebas que fallan.**
  - `BaseBlocksTest`: `STOCK` gana `energy_cable_t4` (cable, 4), `energy_cable_t5` (cable, 5), `accumulator_quantum` (battery, 4), `accumulator_stabilized` (battery, 5) y `station_quantum` (table, 4), todos sin `numbers` ni `fuels`. `CRAFTS` gana `station_quantum` → `{tier: 3, ingredients: {casing_advanced: 2, processor_advanced: 2, crystal_energy: 4, alloy_ender: 4}}`. `stockCraftsAreTodays` comprueba además que los otros cuatro nuevos no tienen `craft`.
  - `TableTypeTest.idOfEachTier`: `id(4) == "station_quantum"`; `id(5)` lanza `IllegalArgumentException`.
  - `BlockRegistryTest.missingQuantumTableComesFromTheJar`: sin `station_quantum.yml` en la carpeta instalada (y luego con `enabled: false`), el registro tiene la mesa del jar y el aviso de siempre. Copiar la forma de la prueba que ya existe para `station_advanced`.
  - `BlockRegistryTest.tableWithAnotherIdIsRejected` (o la que ya lo pruebe): un `type: table` con id `station_mega` y `tier: 4` → motivo `id`.
  - `genericLookOfTiers4And5`: batería 4 → `accumulator_quantum`, batería 5 → `accumulator_stabilized`, cable 4 y 5 → `energy_cable_t4` y `energy_cable_t5`, mesa 4 → `station_quantum` con menú `table`.
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: implementar.**
  - `TABLES` gana `"station_quantum", 4`. `TableType.id` gana `case 4 -> "station_quantum"`.
  - `BlockLook.generic`: `battery` elige por nivel `energy_cell`, `battery_bank`, `accumulator_industrial`, `accumulator_quantum` o `accumulator_stabilized`.
  - Los cinco archivos copian la cabecera del de su tipo (`energy_cable_t3.yml`, `accumulator_industrial.yml`, `station_advanced.yml`) con su id y su nivel. Nombres:

| Id | es | en | pt_BR |
|---|---|---|---|
| `energy_cable_t4` | Cable de energía IV | Energy cable IV | Cabo de energia IV |
| `energy_cable_t5` | Cable de energía V | Energy cable V | Cabo de energia V |
| `accumulator_quantum` | Acumulador cuántico | Quantum accumulator | Acumulador quântico |
| `accumulator_stabilized` | Acumulador estabilizado | Stabilized accumulator | Acumulador estabilizado |
| `station_quantum` | Mesa cuántica | Quantum table | Mesa quântica |

  - Los cuatro sin receta llevan, en lugar de `craft`, la línea de cabecera «Sin craft: por ahora solo /rpgu give; su receta llega con las máquinas de la 4C-2».
  - Las cabeceras de las cuatro mesas dicen «solo station_tech_basic, station_industrial, station_advanced y station_quantum» y «1, 2, 3 o 4». `blocks.id` en los tres idiomas nombra también `station_quantum`.
- [ ] **Paso 4: ver que pasan, y la suite entera.** Instantánea de árbol.

### Task 4: Los 14 materiales

**Archivos:**
- Modificar: `resources/materials.yml`, `resources/lang/{es,en,pt_BR}.yml` (sección de nombres de materiales, junto a `alloy_ender`), `docs/utilities/FEATURES.md`.
- Pruebas: `materials/MaterialsTest`.

**Interfaces:**
- Consume: materiales con `tier` 4 y 5 de la Tarea 1.
- Produce: los ids de la tabla de abajo, con su nivel, para la 4C-2.

- [ ] **Paso 1: escribir la prueba que falla.** `MaterialsTest.newMaterialsOf4C1`: el `materials.yml` de serie carga sin problemas y tiene exactamente estos ids con este nivel. `allMaterialsHaveNamesInAllLanguages`, que ya existe, cubre los nombres.

| Id | Nivel | es | en | pt_BR |
|---|---|---|---|---|
| `silicon` | 3 | Silicio | Silicon | Silício |
| `wafer_silicon` | 3 | Oblea de silicio | Silicon wafer | Wafer de silício |
| `graphite` | 3 | Grafito | Graphite | Grafite |
| `dust_enriched_iron` | 3 | Polvo de hierro enriquecido | Enriched iron dust | Pó de ferro enriquecido |
| `dust_enriched_gold` | 3 | Polvo de oro enriquecido | Enriched gold dust | Pó de ouro enriquecido |
| `dust_enriched_copper` | 3 | Polvo de cobre enriquecido | Enriched copper dust | Pó de cobre enriquecido |
| `scrap` | 2 | Chatarra | Scrap | Sucata |
| `material_dense` | 4 | Material denso | Dense material | Material denso |
| `circuit_quantum` | 4 | Circuito cuántico | Quantum circuit | Circuito quântico |
| `core_advanced` | 4 | Núcleo avanzado | Advanced core | Núcleo avançado |
| `processor_quantum` | 4 | Procesador cuántico | Quantum processor | Processador quântico |
| `component_dimensional` | 4 | Componente dimensional | Dimensional component | Componente dimensional |
| `crystal_stabilized` | 5 | Cristal estabilizado | Stabilized crystal | Cristal estabilizado |
| `material_transcendent` | 5 | Material trascendente | Transcendent material | Material transcendente |

- [ ] **Paso 2: ver que falla.**
- [ ] **Paso 3: implementar.** En `materials.yml`, tres grupos nuevos con comentario: «Intermedios T2–T3 (salen de las máquinas de la 4C-2)», «T4» y «T5», con la nota de que su receta llega con la 4C-2 y que hasta entonces solo se dan con `/rpgu give`. Nombres en los tres `lang/`. `FEATURES.md` añade los siete intermedios al catálogo de materiales, marcados como nuevos de la 4C.
- [ ] **Paso 4: ver que pasan, y la suite entera.** Instantánea de árbol.

### Task 5: Arte

**Archivos:**
- Crear: `utilities/art/fase4c/base.py`. Usa la skill minecraft-models y los materiales y piezas de `utilities/art/fase2/energia.py`. Copia al pack **solo** sus archivos, como `utilities/art/fase4b/generico.py`.
  - Cables T4 y T5 con el formato de brazos de `fase2/construir.py` (`cable_definition`: un `items/energy_cable_t<n>.json` compuesto con seis brazos por flag de `custom_model_data`).
  - `accumulator_quantum` y `accumulator_stabilized`, apagados y `_on`, como `accumulator_industrial`.
  - `station_quantum`, apagada y `_on`, con el estilo de `fase3/mesas.py`. Su menú es el fondo `table` de siempre.
  - Los 14 materiales, como iconos planos.
  - Estilo por nivel (diseño general): T4 oscuro con luz; T5 con runas y cristales.
- Pruebas: `ResourcePackTest` (cada dispositivo y material nuevo tiene su `items/<id>.json`; los acumuladores y la mesa, también `_on`; los cables, seis brazos).

- [ ] **Paso 1: escribir las pruebas que fallan.**
- [ ] **Paso 2: ver que fallan.**
- [ ] **Paso 3: generar el arte** (`python utilities/art/fase4c/base.py`) y mirar las vistas previas. Correr `python tools/validate-models.py` sobre el pack.
- [ ] **Paso 4: enseñar a Sack** las vistas previas, en `E:\Dev\RPGRoll\docs\utilities\arte\fase4c1\` (es la carpeta de arte del checkout principal; solo se escribe ahí la carpeta nueva). **No seguir a la Tarea 6 sin su visto bueno al arte.**
- [ ] **Paso 5: ver que pasan, y la suite entera.** Instantánea de árbol.

### Task 6: Banco, cliente y documentos

- [ ] **Paso 1: pedir a Sack permiso para compilar** el jar de desarrollo de la base y el de Machines (`./gradlew :utilities:jar :utilities-machines:jar -Prpgroll.dev=true --offline`).
- [ ] **Paso 2: montar el banco `utilities-qa-4c1`.**
  - Copias de los volúmenes del banco de Utilities más reciente que tenga dispositivos colocados de la 4B, con la base de **antes** de esta fase.
  - Cuatro puertos libres comprobados con `docker ps` antes de usarlos.
  - Copiar los guiones del banco de origen y hacer `qa4c1.js`.
- [ ] **Paso 3: pasos con bots**, cada uno con su recuento de PASS:

| Paso | Qué comprueba |
|---|---|
| `antes` | Con el jar viejo: anotar los dispositivos colocados, su energía, sus fluidos y su inventario |
| `actualizar` | Cambiar al jar nuevo sin tocar los archivos instalados. Arranque sin errores; `validate` sin problemas nuevos; `station_quantum` viene del jar con su aviso; `energy.yml` viejo sin problemas |
| `conservado` | Lo anotado en `antes` sigue igual |
| `nuevos` | Borrar `materials.yml` y `recipes.yml` y reiniciar (§5.8). `/rpgu give` de los 14 materiales y los cinco dispositivos |
| `t4` | Colocar mesa cuántica, cable T4 y acumulador T4 junto a un generador T1. El acumulador sube su energía y su capacidad es 10 000 000. Una red con un cable T4 y uno T1 pasa lo del T1 |
| `mesa` | Fabricar la mesa cuántica en la mesa avanzada. Añadir a `recipes.yml` una receta de mesa T4 y otra T5 y hacer `/rpgu reload`: la T4 sale en la mesa cuántica y cuesta 100 000 RE; la T5 aparece en `/rpgu admin validate` con el motivo `tier` |
| `permisos` | Un jugador sin `rpgutilities.tier.4` no puede usar la mesa cuántica |

- [ ] **Paso 4: cliente de Sack** (con su permiso). Pasar el banco a 26.3 y hacer `srp publish`. Ver los cinco dispositivos (apagados y encendidos), los brazos de los cables T4 y T5, y los 14 iconos.
- [ ] **Paso 5: documentos.**
  - `BALANCE.md`: `fluid-transfer` de T4 y T5 (16 000 y 64 000 mB) y `energy.4` de la mesa (100 000 RE).
  - `CHANGELOG.md`: la 4C-1.
  - `QA.md`: el banco `utilities-qa-4c1` y sus pasos.
  - `DEVELOPMENT_STATUS.md`: la 4C-1, y como pendiente **antes de la primera venta** la fusión de archivos instalados (§5.8).
  - Instantánea de árbol y registro en el ledger.
- [ ] **Paso 6: pedir a Sack permiso para el commit** y, aparte, para el push.

## Criterios de aceptación

- Niveles 1–5 en bloques, materiales, energía y `MachineSpec`; 1–4 en recetas de mesa; 0 y 6 rechazados.
- Las cifras de T4 y T5 son las de BALANCE; las de T1–T3 no cambian.
- Los cinco dispositivos y los 14 materiales existen con nombre en tres idiomas y arte aprobado por Sack.
- La mesa cuántica se fabrica en la mesa avanzada y fabrica recetas T4.
- Un servidor de antes actualiza sin perder nada colocado (banco, `conservado`).
- Banco PASS y cliente visto.

## Fuera de esta parte

- Las nueve máquinas, la recicladora y `recycle:`, `import: decompression` y `import: stonecutting` (4C-2).
- Las recetas de los cuatro dispositivos y los 14 materiales, y la del material denso en `compactor.yml` (4C-2).
- La prueba del tope por mineral en cadena (4C-2, cuando existan las recetas).
- Generadores T4/T5, mesa T5, mejoras de nivel 4 o 5.
- La fusión de archivos instalados (antes de la primera venta).
