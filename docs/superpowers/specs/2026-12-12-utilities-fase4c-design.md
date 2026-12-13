# RPGRoll Utilities, fase 4C: niveles 4 y 5, materiales nuevos y nueve máquinas de recetas — diseño (2026-12-12)

Parte del diseño general `2026-11-25-rpgroll-utilities-design.md`. Lo que aquí no se dice sigue como en el diseño general,
en el de la 4B (`2026-12-03-utilities-fase4b-fluidos-design.md`) y en el de los dispositivos en YAML
(`2026-12-04-utilities-dispositivos-yaml-design.md`).

## 1. Intención

La 4C completa las máquinas de recetas del catálogo de Machines antes de las que tocan el mundo (4D) y los multibloques
(4E). La primera venta (Base + Machines, acceso anticipado) espera a que estén las cinco partes de la fase 4.

Son nueve máquinas: pulverizadora, descompactadora, cortadora, separadora, centrifugadora, enriquecedora, ensambladora,
recicladora y fabricadora molecular. Con los materiales de hoy, varias repetirían lo que ya hace otra (la pulverizadora y la
trituradora; la separadora y la centrifugadora) y la enriquecedora no tendría qué enriquecer. Por eso Sack decidió
**ampliar los materiales** y subir la progresión a **T4 y T5** (2026-12-12): cada máquina tiene un papel propio y la
cadena llega hasta los materiales que el catálogo ya reservaba para T4 y T5.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Niveles de energía 4 y 5 con las cifras de `BALANCE.md`: T4 = 10 000 000 RE y 10 000 RE/t; T5 = 100 000 000 RE y
  50 000 RE/t.
- Dispositivos nuevos de la base para esos niveles: cable T4 y T5, un acumulador T4 y otro T5, y la mesa cuántica (T4).
- Los materiales T4 y T5 del catálogo que no son de Arcane, más unos intermedios nuevos que dan trabajo a las máquinas
  (sección 5.3).
- Las nueve máquinas, cada una con un papel que no hace ninguna otra.
- Todo como archivos de `blocks/`, con su receta y su arte, como los bloques de la 4B.

**No objetivos**
- Generadores T4 o T5. El generador cuántico y los reactores llegan con los multibloques (4E) o después. Hasta entonces,
  las máquinas T4 y T5 se alimentan con generadores T1–T3 a través de cables y acumuladores T4/T5.
- Mesa T5: los materiales T5 solo los hace la fabricadora molecular.
- Materiales de Arcane (`essence_arcane`, `soul_fragment`, `crystal_magic`, `dust_arcane`, `catalyst`, `core_infusion`):
  fase 10.
- Mejoras de nivel 4 o 5 y los otros diez tipos de mejora.
- Inalámbrico, discos, tuberías (fases 5 y 6) y Bedrock.
- Tocar las cifras de T1–T3 que ya existen.

**Antiobjetivos** (aunque funcione, sería un fracaso)
- Una vuelta de recetas que saque más de lo que mete, con las máquinas nuevas o con la recicladora.
- Pasar de 4 polvos por mineral bruto (`max-yield-per-raw`), con la enriquecedora o sumando máquinas.
- Que un servidor ya instalado pierda o cambie algo colocado al actualizar: dispositivos, energía, fluidos, contenido.
- Que un `lang/` o un `blocks/` editado por el dueño rompa el arranque o pierda sus cambios.
- Que la recicladora deshaga ítems de otros plugins, ítems con encantamientos o datos de jugador, o algo que no esté en
  su lista.

## 3. Restricciones

- Las de la 4A y la 4B siguen: paquete y namespace `rpgroll_utilities`, `SafeMath` y `long`, nada de SQL en el hilo
  principal, ninguna tarea por dispositivo, textos en es, en y pt_BR, no tocar `common/`, `recipes/` ni `machines/`.
- En `…utilities.api` solo se añade. `MachineSpec` comprueba hoy `tier` de 1 a 3; abrirlo a 1–5 deja válido todo lo que
  ya lo era, así que se acepta como cambio compatible. No se quita ni se renombra nada del paquete.
- Las migraciones solo van hacia delante. Esta fase no debería necesitar ninguna tabla nueva; si aparece, es una
  migración de la base.
- `GainCheck` y `max-yield-per-raw` deciden: una receta que los incumple se omite con aviso, también las de los
  archivos que traiga el jar.
- Preguntar a Sack antes de compilar; sin commit, push, tienda ni producción sin su permiso.

## 4. Enfoques considerados

**Qué materiales usan las nueve máquinas**

| Enfoque | Cómo es | Por qué no / por qué sí |
|---|---|---|
| A · Con lo que ya existe | Papeles con ítems del juego y los materiales T1–T3 | Menos trabajo, pero varias máquinas se parecen y la fabricadora molecular no tiene a dónde llegar |
| **B · Ampliar materiales y niveles (elegido por Sack)** | Niveles 4 y 5, materiales T4/T5 del catálogo e intermedios nuevos | Cada máquina tiene un papel; la cadena llega hasta T5. Más trabajo y hay que balancear |

**Hasta dónde subir**: solo T4, o T4 y T5. Sack eligió **T4 y T5**.

**Cómo repartir el trabajo**

| Enfoque | Cómo es | Por qué |
|---|---|---|
| **Dos partes, como la 4B (elegido por Sack)** | 4C-1 en la base; 4C-2 en Machines | Lo arriesgado (topes de nivel en la base y en `api`) se revisa solo y queda en main antes de montar las máquinas encima |
| Todo de una vez | Un plan, un banco | Más rápido hasta la primera prueba, pero una revisión enorme y un fallo de niveles bloquea las nueve máquinas |

## 5. Diseño

### 5.1 Niveles 4 y 5 (4C-1, base)

- `energy.yml` gana `tiers.4` y `tiers.5` con las cifras de `BALANCE.md`. `fluid-transfer`: 16 000 mB en T4 y 64 000 mB en
  T5 (decisión mía, sigue la progresión ×4 de T1–T3). Un `energy.yml` instalado sin esas secciones usa los valores por
  defecto y no avisa de nada roto.
- El nivel válido pasa de 1–3 a 1–5 en todos los sitios que hoy lo fijan: `BlockFile` (bloques), `RecipesConfig`
  (recetas de mesa), `MaterialsConfig` (materiales), `EnergyConfig` y `MachineSpec` (api). Los textos de ayuda de los YAML
  y de los mensajes de validación que dicen «1 a 3» pasan a «1 a 5».
- `recipes.yml` gana `energy.4` (coste de fabricar en la mesa T4). Valor propuesto: 100 000 RE (sigue el ×10). No hay
  `energy.5` porque no hay mesa T5; una receta de mesa con `tier: 5` se omite con el motivo `tier`.

### 5.2 Dispositivos nuevos de la base (4C-1)

Un archivo de `blocks/` por dispositivo, con el formato y las cabeceras de los que ya existen:

| Id | Tipo | Nivel | Papel |
|---|---|---|---|
| `energy_cable_t4` | cable | 4 | Cable de energía IV |
| `energy_cable_t5` | cable | 5 | Cable de energía V |
| `accumulator_quantum` | battery | 4 | Acumulador cuántico |
| `accumulator_stabilized` | battery | 5 | Acumulador estabilizado |
| `station_quantum` | table | 4 | Mesa cuántica (está en el catálogo) |

- La mesa cuántica entra en `BlockFile.TABLES` con nivel 4: no se copia ni se quita, y si falta su archivo se usa la del
  jar, como las otras tres.
- Las recetas de estos cinco: los cables y el acumulador T4 en la mesa cuántica; el acumulador T5 solo en la
  fabricadora molecular (la receta vive en su archivo de máquina). Los números, en la sección 9.
- Los cables T4 y T5 se unen a los de otros niveles como hoy: manda el más lento.

### 5.3 Materiales nuevos (4C-1)

En `materials.yml`, con nombre en los tres idiomas y arte. Del catálogo (T4 y T5 que no son de Arcane):

| Id | Nivel | Se hace en |
|---|---|---|
| `material_dense` | 4 | Compactadora (máquina de la 4A), desde grafito y polvo de obsidiana |
| `circuit_quantum` | 4 | Ensambladora |
| `core_advanced` | 4 | Mesa cuántica |
| `processor_quantum` | 4 | Ensambladora |
| `component_dimensional` | 4 | Mesa cuántica |
| `crystal_stabilized` | 5 | Fabricadora molecular |
| `material_transcendent` | 5 | Fabricadora molecular |

Intermedios nuevos (decisión mía; no están en el catálogo y se añaden a FEATURES.md):

| Id | Nivel | Sale de | Sirve para |
|---|---|---|---|
| `silicon` | 3 | Separadora (arena) | Obleas |
| `wafer_silicon` | 3 | Cortadora (silicio) | Circuito y procesador cuánticos |
| `graphite` | 3 | Centrifugadora (polvo de carbón) | Material denso, acumuladores T4/T5 |
| `dust_enriched_iron` | 3 | Enriquecedora (hierro bruto) | Núcleo avanzado; se funde a hierro |
| `dust_enriched_gold` | 3 | Enriquecedora (oro bruto) | Circuito cuántico; se funde a oro |
| `dust_enriched_copper` | 3 | Enriquecedora (cobre bruto) | Cable T4; se funde a cobre |
| `scrap` | 2 | Recicladora (lo que se pierde) | Pulverizadora: chatarra a polvo de hierro, con pérdida |

**Recetas en cada parte.** En la 4C-1 solo lleva receta la mesa cuántica: en la mesa T3 y en su archivo de bloque, con
materiales T3 (carcasa avanzada, procesador avanzado, cristal energético y aleación de Ender). Los otros cuatro
dispositivos y los 14 materiales existen, con nombre y arte, pero en la 4C-1 solo se dan con `/rpgu give`: casi todos
piden algo que sale de una máquina nueva. Todas sus recetas, también las de mesa cuántica y la del material denso en
`compactor.yml`, entran en la 4C-2. Así ninguna receta de la 4C-1 depende de lo que aún no existe y no hay que cambiarlas
dos veces.

### 5.4 Las nueve máquinas (4C-2, Machines)

Cada una es un `blocks/<id>.yml` de tipo `machine`. Niveles del catálogo; ranuras y fluidos, propuesta mía.

| Id | Nivel | Papel propio | Código nuevo |
|---|---|---|---|
| `pulverizer` | 2 | Lo que no es mineral: flores y plantas a tintes, lana a hilo, ladrillos y vidrio a arena, chatarra a polvo de hierro | No |
| `decompactor` | 2 | Comprimidos al revés (x5 a x4… a 9 bloques) y bloques de metal a lingotes | `import: decompression` |
| `cutter` | 2 | Las recetas del cortapiedras del juego, y lingote a varillas, placa a tornillos, silicio a obleas, con más rendimiento que la mesa | `import: stonecutting` |
| `separator` | 3 | Arena y grava a silicio, pedernal y pepitas (con `extra`) | No |
| `centrifuge` | 3 | Polvo de carbón a grafito; fluidos a subproductos (lava a polvo de obsidiana, crudo a grafito y combustible) | No |
| `enricher` | 3 | Mineral bruto + agua destilada a polvo enriquecido; el total por mineral respeta el tope de 4 | No |
| `assembler` | 3 | Seis entradas: circuitos y procesadores más baratos que en la mesa, y el circuito y el procesador cuánticos | No |
| `recycler` | 3 | Deshace piezas de Utilities con pérdida: devuelve parte de los ingredientes de su receta y `scrap` | Sí (5.5) |
| `molecular_fabricator` | 5 | Los materiales T5 y el acumulador T5 | No |

- `import: decompression` trae, al revés, las recetas de compresión de la base (las que hoy trae `import: compression`).
  Cada nivel da exactamente 9 del anterior, como en la mesa; `GainCheck` las acepta porque son la vuelta exacta.
- `import: stonecutting` trae las recetas del cortapiedras del juego, solo las del namespace `minecraft`, igual que
  `import: smelting` con el horno.
- Lo demás es solo YAML, recetas y arte.

**Tope por mineral en cadena.** La comprobación `yield` de hoy mira cada receta que gasta mineral bruto, no la cadena
(bruto → polvo enriquecido → lingote → polvo…). Para las recetas de serie se añade una **prueba unitaria** que recorre
todas las recetas del jar y calcula, por cada mineral bruto, lo más que se puede sacar siguiendo cualquier camino: no
puede pasar de 4. No hay comprobación nueva en el servidor: las recetas que edite el dueño siguen con la de hoy, receta
por receta. Para que la cadena sea fácil de acotar, el polvo enriquecido solo se funde 1:1 a lingote y ninguna receta lo
multiplica.

### 5.5 Recicladora

- La clave `recycle:` es del tipo `machine` y la leen `BlockFile` y `RecipesConfig` en la base, que ya leen todas las
  recetas de máquina y las de mesa; la 4C-2 toca también la base para esto. Machines solo trae el archivo.
- Lee las recetas de **mesa** de Utilities (base y expansiones) y, para cada pieza de su lista, genera una receta inversa:
  la pieza entra y salen los ingredientes de su receta multiplicados por `return-percent` (50 por defecto), redondeando
  hacia abajo cada ingrediente, más `scrap` por lo perdido.
- Solo recicla ids de Utilities que estén en su lista (`recycle:` en su archivo). Por defecto: placas, engranajes,
  circuitos, carcasas, motores y procesadores. Nunca ítems vanilla, de otros plugins, con encantamientos, con nombre
  cambiado ni con datos de jugador: la entrada se reconoce igual que en las demás máquinas, por su id de Utilities, y
  además tiene que ser igual al ítem limpio de ese id (`isSimilar`).
- Las recetas generadas pasan por `GainCheck` como las demás: si alguna diera vueltas con ganancia, se omite con aviso.
- Si `return-percent` deja una receta sin ninguna salida, esa pieza no se recicla y queda en el log.

### 5.6 Arte

Con la skill minecraft-models y el visto bueno de Sack antes de compilar, con el estilo por nivel del diseño general
(T4: oscuro con luz; T5: runas y cristales):
- 4C-1: los dos cables, los dos acumuladores, la mesa cuántica y los 14 materiales.
- 4C-2: modelo apagado y encendido, y fondo de menú, de las nueve máquinas.

### 5.7 Pruebas y banco

- Unitarias: niveles 1–5 en cada cargador (y que 0 y 6 se rechazan), `energy.yml` viejo sin T4/T5, recetas de mesa T4,
  `import: decompression` y `stonecutting`, la recicladora (pérdida, redondeo, lista, ítems que no recicla, `GainCheck`),
  tope por mineral con la enriquecedora en la cadena completa.
- Banco Docker nuevo por parte, como en la 4B: bots en 26.1.2 y RCON en 26.3. En la 4C-1, un servidor con la base
  actual que se actualiza sin perder nada colocado; en la 4C-2, la cadena completa desde mineral hasta un material T5.
- Rendimiento: 100 máquinas de la 4C-2 a la vez, con MSPT medido.
- Prueba en el cliente de Sack al final de cada parte.

### 5.8 Servidores ya instalados

Utilities no está publicado: solo hay instalaciones en los bancos. La base copia `materials.yml`, `energy.yml` y
`recipes.yml` solo si faltan, y un `blocks/<id>.yml` instalado manda sobre el del jar; así que un servidor con archivos de
antes no ve los materiales nuevos ni las recetas nuevas de una máquina que ya tenía. En esta fase no se hace fusión de
archivos: lo colocado (base de datos) se conserva, y los archivos de configuración de un servidor viejo se renuevan a mano
(en el banco, borrándolos). La fusión de archivos editados queda anotada en DEVELOPMENT_STATUS como pendiente **antes de
la primera venta**. `energy.yml` no necesita nada: sin `tiers.4` y `tiers.5` usa los valores por defecto.

### 5.9 Arte y cierre

El arte es una tarea más de cada plan. El plan se puede escribir y ejecutar sin el arte aprobado, pero no se compila para
el banco ni para el cliente sin el visto bueno de Sack al arte.

## 6. Decisiones de Sack (2026-12-12)

1. Ampliar los materiales en vez de hacer las nueve con lo que ya existe.
2. Subir hasta T4 y T5 en esta fase.
3. Partir la fase en 4C-1 (base) y 4C-2 (máquinas).

## 7. Decisiones mías (Sack puede cambiarlas al aprobar)

1. Los materiales T5 y el acumulador T5 solo los hace la fabricadora molecular; no hay mesa T5.
2. Sin generadores T4/T5 en esta fase.
3. Ids nuevos: `accumulator_quantum`, `accumulator_stabilized`, `energy_cable_t4`, `energy_cable_t5`, y los siete
   intermedios de 5.3.
4. `fluid-transfer` de 16 000 y 64 000 mB, y 100 000 RE por receta de mesa T4.
5. Recicladora con lista cerrada y 50 % por defecto.
6. Abrir `MachineSpec` a niveles 1–5 se considera compatible.
7. El papel de cada máquina en 5.4.
8. En la 4C-1 solo la mesa cuántica tiene receta; las demás recetas nuevas entran en la 4C-2.
9. El tope por mineral en cadena se comprueba con una prueba unitaria sobre las recetas de serie, no en el servidor.
10. Sin fusión de archivos instalados en esta fase (5.8); queda pendiente antes de la primera venta.
11. `recycle:` se lee en la base, junto al resto de recetas de máquina.

## 8. Tamaño y orden

Dos planes, cada uno con sus pruebas, su banco, su revisión final y su cierre (docs, compilación con permiso, commit con
permiso):

1. **4C-1 · Niveles 4 y 5 en la base.** Topes 1–5, `energy.yml`, los cinco dispositivos, los 14 materiales con su arte y
   la receta de la mesa cuántica. Al acabar, un servidor actualizado sigue igual y además tiene
   T4/T5 disponibles.
2. **4C-2 · Las nueve máquinas.** Los dos `import` nuevos, la recicladora, los nueve archivos con sus recetas y arte, y
   las recetas de los dispositivos y materiales de la 4C-1, que cierran la cadena hasta T5.

## 9. Lo que se deja al constructor

- Los números finales de cada receta, cada máquina (ticks, energía, ranuras, fluidos) y cada dispositivo, dentro de las
  reglas de `BALANCE.md`, de `GainCheck` y del tope por mineral. Regla: cada nivel cuesta claramente más que el anterior y
  ningún camino nuevo abarata algo de T1–T3 por debajo de su receta de mesa, salvo los que este diseño dice que son más
  baratos (cortadora y ensambladora), y aun así sin ganancia en vuelta.
- Nombres de clases y la forma exacta de los dos `import` y de la recicladora.
- El orden de las tareas dentro de cada plan.
