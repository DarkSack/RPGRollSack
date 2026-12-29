# RPGRoll Utilities — Balance

Estado: valores iniciales propuestos (Fase 0). Todos se configuran. Se ajustan con datos de Sackito en
la fase 14.

## 1. Energía (RE)

| Nivel | Capacidad de referencia | Transferencia de referencia |
|---|---:|---:|
| T1 | 10 000 RE | 100 RE/t |
| T2 | 100 000 RE | 500 RE/t |
| T3 | 1 000 000 RE | 2 000 RE/t |
| T4 | 10 000 000 RE | 10 000 RE/t |
| T5 | 100 000 000 RE | 50 000 RE/t |

Generadores iniciales (propuesta, RE por tick de funcionamiento):
- Carbón: 20 RE/t, 1600 ticks por carbón (32 000 RE por pieza).
- Solar: 4 RE/t de día, con cielo despejado.
- Lunar: 2 RE/t de noche.
- Lava: 40 RE/t, 1000 mB → 20 000 RE.
- Biomasa: 10 RE/t.

Regla: ninguna fuente renovable sin coste (solar, eólica, hidráulica) puede superar a una de
combustible del mismo nivel.

**Valores de la 0.2.0 (`energy.yml`, fase 2).** No cambió ningún valor de la propuesta; se fijaron los que faltaban:
- T1–T3 como en la tabla. Las baterías y los búferes de los generadores y de la estación usan la capacidad de su
  nivel; los cables, su transferencia.
- Carbón: 20 RE/t, 1600 ticks por carbón o carbón vegetal y 16 000 por bloque de carbón.
- Solar: 4 RE/t de día (0–12 000), con luz de cielo 15 encima y sin tormenta.
- Lava: 40 RE/t; un cubo da 20 000 RE (500 ticks) y devuelve el cubo vacío. Desde la 4B-2, 1 000 mB de su depósito dan lo mismo.
- Biomasa: 10 RE/t, 200 ticks por ítem de la lista `biomass.items`.
- Red: reparte cada 10 ticks (`network.interval-ticks`) y sin pérdida (`network.loss-percent: 0`).
- Compresión: x1 = 9 bloques y cada nivel, 9 del anterior (x5 = 59 049). Descomprimir devuelve exactamente 9.

**Generador de combustión T2 (4B-2).** 100 RE/t y 1 mB de `fuel` por tick: 1 000 mB dan 100 000 RE. La cuenta de la cadena, por
carbón:

| Paso | Entra | Sale | RE |
|---|---|---|---:|
| Licuadora | 1 carbón | 500 mB de crudo | −4 000 |
| Refinadora | 500 mB de crudo | 500 mB de combustible | −4 000 |
| Generador de combustión | 500 mB de combustible | — | +50 000 |
| **Neto** | 1 carbón | — | **42 000** |

El mismo carbón en el generador de carbón da 32 000 RE, así que la cadena rinde un 31 % más. Un bloque de carbón da 378 000 RE
por la cadena y 320 000 quemado. La biomasa no da crudo: ninguna fuente renovable entra en esta cadena. Lo comprueba
`MachinesYmlTest.chainBeatsCoal`.

## 2. Consumo de máquinas

Fórmula base: `consumo_por_tick × duración_ticks = energía_por_operación`.
- Trituradora T2: 20 RE/t × 100 t = 2000 RE por mineral.
- Horno eléctrico: 10 RE/t × 100 t.

**Máquinas de la 4A (`blocks/<id>.yml` de Machines desde la 4B-1, `ticks` y `energy` de cada una; una receta puede llevar los suyos):**

| Máquina | Nivel | Tiempo | RE por operación | RE/t |
|---|---|---:|---:|---:|
| Horno eléctrico | T1 | 100 t | 1 000 | 10 |
| Trituradora | T2 | 100 t | 2 000 | 20 |
| Fundidora de aleaciones | T2 | 200 t | 4 000 | 20 |
| Compactadora | T2 | 40 t | 400 | 10 |
| Prensa industrial | T2 | 80 t | 1 600 | 20 |

**Máquinas de la 4B-2, con fluidos.** Cada depósito es de 8 000 mB. Las recetas con otro tiempo u otro coste los llevan en su
archivo.

| Máquina | Nivel | Tiempo | RE por operación | RE/t | Qué hace |
|---|---|---:|---:|---:|---|
| Lavadora de minerales | T3 | 160 t | 6 400 | 40 | Mineral + 1 000 mB de agua → 2 polvos y un 50 % de un tercero |
| Purificadora | T3 | 200 t | 10 000 | 50 | Mineral + 1 000 mB de agua destilada → 3 polvos |
| Destilador | T2 | 100 t | 2 000 | 20 | 1 000 mB de agua → 1 000 mB de agua destilada |
| Extrusora | T2 | 20–100 t | 200–2 000 | 10–20 | Adoquín, piedra y basalto sin gastar nada; la obsidiana gasta 1 000 mB de lava |
| Licuadora | T3 | 40–400 t | 400–36 000 | 10–90 | Hielo, magma, metales (100 mB por lingote o polvo) y carbón → líquido |
| Solidificadora | T3 | 40–200 t | 400–2 000 | 10 | Agua → hielo; 100 mB de metal → lingote; 900 mB → bloque |
| Refinadora | T3 | 100 t | 4 000 | 40 | 500 mB de crudo → 500 mB de combustible |
| Cristalizadora | T3 | 200–400 t | 4 000–20 000 | 20–50 | 4 de arena → cuarzo; polvo de diamante y 4 de piedra luminosa → cristal energético |

**Máquinas de la 4C-2.** La ensambladora y la fabricadora molecular tienen seis entradas, cada ingrediente en la suya. Tiempo y
coste son los de serie de cada máquina; las recetas con otros los llevan en su archivo.

| Máquina | Nivel | Tiempo | RE por operación | RE/t | Qué hace |
|---|---|---:|---:|---:|---|
| Pulverizadora | T2 | 60 t | 1 200 | 20 | Flores → el doble de tinte, lana → 3 hilos, vidrio y piedras → arena, caña → 2 azúcares, 9 de chatarra → polvo de hierro |
| Descompactadora | T2 | 40 t | 400 | 10 | Bloque → 9, lingote → 9 pepitas y los comprimidos al revés |
| Cortadora | T2 | 10–120 t | 100–4 000 | 10–34 | Todo lo del cortapiedras; lingote → 2 varillas, placa → 10 tornillos, silicio → 2 obleas |
| Separadora | T3 | 120 t | 6 000 | 50 | 4 de arena → silicio y, a veces, cuarzo o pepita de oro; 2 de grava → pedernal y, a veces, pepita de hierro |
| Centrifugadora | T3 | 160 t | 8 000 | 50 | 4 polvos de carbón → grafito; 1 000 mB de lava → polvo de obsidiana; 1 000 mB de crudo → 500 mB de combustible y grafito |
| Enriquecedora | T3 | 240 t | 16 000 | 67 | Mineral bruto + 2 000 mB de agua destilada → 3 polvos enriquecidos y un 50 % de un cuarto |
| Ensambladora | T3 | 100–600 t | 3 000–200 000 | 30–334 | Circuitos y procesadores: el doble que la mesa, y los cuánticos |
| Recicladora | T3 | 100 t | 2 000 | 20 | Pieza → la mitad de lo que cuesta, hacia abajo, y 1 de chatarra |
| Fabricadora molecular | T5 | 400–1 200 t | 1 000 000–5 000 000 | 2 500–4 167 | Cristal estabilizado, material trascendental y acumulador estabilizado |

**Máquinas de la 4D-1**, las que trabajan con lo que ya tienen dentro.

| Máquina | Nivel | Tiempo | RE por operación | Qué hace |
|---|---|---:|---:|---|
| Fabricador automático | T3 | 40 t | 800 | Una receta de la mesa de crafteo |
| Encantador automático | T3 | 200 t | 20 000 | Un libro; 40 puntos de experiencia por nivel que deja, el doble si es de tesoro |
| Desencantador | T3 | 200 t | 20 000 | Un encantamiento a un libro; la mitad de puntos que ponerlo |
| Reparadora | T2 | 100 t | 4 000 | Una unidad de material quita un cuarto del desgaste máximo |
| Cervecería automática | T3 | 400 t por paso | 4 000 por paso | 3 botellas y 1 000 mB de agua → 3 pociones; sin polvo de blaze |
| Generador de bloques | T2 | 40, 60, 100 y 80 t | 1 000, 2 400, 4 600 y 3 000 | 250 mB → tierra, grava o arena; 500 mB → arcilla |
| Clasificador | T2 | 16 ítems cada 10 t | 10 por ítem | Reparte por caras |

- **Experiencia:** un punto son 20 mB. Se cuenta en puntos, no en niveles: meter y sacar no gana ni pierde nada. Encantar y
  desencantar lo mismo gasta puntos las dos veces.
- **Generador:** la grava y la arena cuestan más RE que sacarlas de la extrusora y la trituradora, y no da nada de lo que salga
  un metal nuevo. Dos pruebas lo comprueban.

**Máquinas de la 4D-2**, las que tocan el mundo.

| Máquina | Nivel | Ritmo | RE | Qué hace |
|---|---|---:|---:|---|
| Minero mecánico | T2 | 40 t | 800 por bloque | Rompe el bloque de delante con un pico de hierro (`tool`) |
| Colocador de bloques | T2 | 20 t | 200 por bloque | Pone un bloque delante |
| Usuario mecánico | T2 | 20 t | 400 por uso | Usa herramientas, polvo de hueso, panal, tijeras o botellas en el bloque de delante |
| Pescador automático | T2 | 400 t | 6 000 por captura | 85 % pescado, 10 % basura y 5 % tesoro; pide 12 fuentes de agua |
| Recolector de objetos | T1 | 16 pilas por segundo | 20 por pila | Zona de 4 bloques a cada lado |
| Recolector de experiencia | T2 | 16 orbes por segundo | 20 por orbe | Zona de 6 bloques; guarda 64 000 mB (3 200 puntos) |
| Alimentador automático | T2 | 4 animales por segundo | 200 por animal | Zona de 5 bloques; deja de criar con 24 animales |
| Detector industrial | T2 | una vez por segundo | 20 cada vez | Zona de 8 bloques; no lleva mejoras |

- **Minero:** picar un bloque cuesta más RE que sacar una piedra de la extrusora. Una prueba lo comprueba.
- **Pescador:** nada de lo que pesca lo convierte otra máquina en metales ni gemas. Una prueba lo comprueba.
- **Alimentador:** cada cría come como mucho una vez por minuto, y a un animal sin pareja no se le da nada.

**Varios bloques (4E).** Hacen varias operaciones a la vez; cada una cuesta lo mismo que sola y tarda lo mismo que una. La mejora de
paralelo multiplica la tanda.

| Máquina | Nivel | Tanda | Ticks | RE por operación (propia) | Hereda | Forma y carcasas |
|---|---|---:|---:|---:|---|---|
| Horno industrial | T3 | 32 | 100 | 1 000 | Horno eléctrico | 3×3×3, 26 industriales |
| Refinería | T4 | 16 | 200 | 16 000 | Destilador (100 ticks, 2 000 RE) | 3×5×3, 44 cuánticas |
| Procesador de minerales | T4 | 16 | 300 | 20 000 | Enriquecedora | 5×3×3, 44 cuánticas |
| Ensambladora industrial | T4 | 8 | 600 | 100 000 | Ensambladora | 5×2×3, 29 cuánticas |

- **Procesador:** 3 lingotes y otro la mitad de las veces, 3,5 de media, con 2 000 mB de agua destilada. Es lo que da la
  enriquecedora en polvo, ya fundido.
- **Refinería:** 1 000 mB de crudo dan 1 000 mB de combustible y un grafito.
- **Núcleo avanzado y componente dimensional:** lo mismo que en la mesa; se gana tiempo, no materiales.
- Una tanda de 8 de `processor_quantum` pide más RE por tick de la que entra por un cable de T4: va más despacio, no se para.
- La RE por tick se redondea hacia arriba, como en todas: 100 000 RE en 600 ticks son 167 por tick, 100 200 en total.

Los tanques guardan 16 000, 64 000 y 256 000 mB (T1 a T3). La bomba T2 gasta 200 RE por fuente y quita una por segundo como
mucho. Por cada cara de salida pasan hasta 250, 1 000 y 4 000 mB en cada empuje, según el nivel (`fluid-transfer`). Desde
la 4C-1, T4 y T5 pasan 16 000 y 64 000 mB.

El búfer y la transferencia son los de su nivel en `energy.yml`. Una receta no puede gastar por tick más de 1/20 del
búfer de su máquina. Desde la 4B-1, `blocks.energy-multiplier` y `blocks.time-multiplier` del `config.yml` de Machines
multiplican la energía (redondeada hacia arriba) y los ticks (al entero más cercano) de todas sus máquinas; valen 1,0.

Mejoras (por unidad, con rendimientos decrecientes `efecto_n = efecto × 0.8^(n-1)`):

| Mejora | Efecto | Penalización |
|---|---|---|
| Velocidad | −25 % de duración | +40 % de consumo por tick |
| Eficiencia | −15 % de energía por operación | — |
| Capacidad | +50 % de búfer de energía | — |
| Paralelo | +1 operación simultánea (máx. 4) | consumo × operaciones |

**Cómo se juntan (4A).** Cada máquina tiene 4 ranuras de mejora y cada mejora ocupa una. Los efectos repetidos **se
multiplican**, no se suman: la segunda de velocidad quita el 20 % de lo que queda (25 % × 0,8), y así. Sumados, cuatro de
velocidad harían cada operación más barata, y la mejora existe justo para pagar el tiempo con energía. Todo se redondea
hacia arriba. Con la trituradora (100 t y 2 000 RE):

| Mejoras del mismo tipo | 0 | 1 | 2 | 3 | 4 |
|---|---:|---:|---:|---:|---:|
| Velocidad: ticks por operación | 100 | 75 | 60 | 51 | 44 |
| Velocidad: RE por tick | 20 | 28 | 37 | 47 | 56 |
| Velocidad: RE por operación | 2 000 | 2 100 | 2 220 | 2 397 | 2 464 |
| Eficiencia: RE por tick | 20 | 17 | 15 | 14 | 13 |
| Eficiencia: RE por operación | 2 000 | 1 700 | 1 500 | 1 400 | 1 300 |
| Paralelo: operaciones a la vez (y consumo ×) | 1 | 2 | 3 | 4 | 4 |

La cuarta de paralelo no hace nada: el tope es 4 a la vez. Cambiar las mejoras no toca la operación en marcha; valen para
la siguiente. La mejora de capacidad está aplazada. Estos números se comprobaron en el banco con las cinco máquinas
(`QA.md`, fase 4A).

Topes duros: duración mínima de 5 ticks, ningún multiplicador de producción por encima de ×4 y ninguna
eficiencia por debajo del 25 % del consumo base.

## 3. Procesamiento de minerales (economía de materiales)

| Ruta | Rendimiento por mineral bruto | Nivel |
|---|---|---|
| Horno vanilla | 1 lingote | — |
| Trituradora | 2 polvos → 2 lingotes | T2 |
| Lavadora | 2,5 de media (2 o 3 polvos) | T3 |
| Purificadora, con agua destilada | 3 | T3 |
| Enriquecedora, con el doble de agua destilada | 3,5 de media (3 o 4 polvos) | T3 |

Fortuna y procesamiento no se multiplican entre sí más allá de un tope (`max-yield-per-raw` en `recipes.yml`, 4 por
defecto). Cuenta lo máximo que puede salir, con las salidas de suerte incluidas. Se mide por mineral bruto; un bloque de mineral
de cobre cuenta como los 3 brutos que suelta, y por eso da el triple que uno de hierro en la trituradora y en las dos de lavado.

**Mesas de la fase 3 (`recipes.yml`).** Las mesas no multiplican minerales: un lingote da un polvo y dos polvos de
hierro y dos de carbón dan un acero. Sirven para llegar a T3 solo con la base. Rendir más que el horno vanilla queda para
las máquinas de Machines (tabla de arriba), que además lo automatizan.

- 52 recetas: 22 en la mesa T1, 17 en la T2 (una más desde la 4B-2: el generador de combustión) y 8 en la T3 (una más
  desde la 4C-1: la mesa cuántica). En la mesa cuántica (T4),
  desde la 4C-2, cinco: núcleo avanzado, componente dimensional, cables IV y V y acumulador cuántico. Una mesa hace también las recetas de las inferiores, y el
  crafteo es instantáneo.
- Coste en RE: las recetas T1 no gastan nada en ninguna mesa. Cada receta T2 gasta 1 000 RE y cada T3 10 000 RE
  (`energy.2` y `energy.3`; una receta puede fijar el suyo). Con un generador de carbón (20 RE/t) son 2,5 s y 25 s.
  Desde la 4C-1, cada receta T4 gasta 100 000 RE (`energy.4`). No hay mesa T5: una receta de mesa T5 se omite con el
  motivo `tier`.
- La T1 no tiene búfer. La T2, la T3 y la cuántica (T4) usan el de su nivel en `energy.yml`: 100 000, 1 000 000 y
  10 000 000 RE.
- `dust_diamond` y `dust_obsidian` pasan a T2 y ninguna receta T1 los pide.
- La primera mesa se hace en la mesa de trabajo vanilla con 4 lingotes de cobre, 1 de hierro, 1 mesa de trabajo y 3
  piedras.

Coste hasta cada mesa, calculado a partir de `recipes.yml` y comprobado en el banco (`QA.md`, fase 3, A2):

| Mesa | Vanilla | RE |
|---|---|---:|
| T2, con la primera mesa ya hecha | 34 hierros, 10 cobres, 4 redstone, 2 oros y 1 mesa de herrería | 0 |
| T3, con una T2 ya hecha | 109 hierros, 37 cobres, 48 carbones, 12 redstone, 6 oros, 4 cuarzos, 2 pistones, 4 obsidianas y 2 diamantes | 56 000 |

En el banco, la cadena completa (primera mesa, T2, 3 generadores de carbón, 12 cables, T3 y un cristal energético) pidió
393 ítems vanilla, de ellos 192 lingotes de hierro y 79 de cobre, más 69 000 RE. Tres generadores llenaron la T2 en 83 s.

**Máquinas de la 4A (`blocks/<id>.yml` de Machines).**

- El máximo es de 2 polvos por mineral bruto, y cada polvo da un lingote. Un bloque de mineral (conseguido con toque de
  seda) da lo mismo que su mineral bruto. La lavadora (2,5) y la purificadora (3) son de la 4B-2.
- La trituradora también deshace lingotes en un polvo, sin ganancia.
- La fundidora da el doble que la mesa con los mismos ingredientes y la prensa gasta la mitad de metal en las placas.
- El horno eléctrico hace además las recetas de horno del juego (solo las de `minecraft`), sin dar experiencia. La
  compactadora hace también los bloques comprimidos.
- Desde la 4C-2, la enriquecedora da hasta 4, el tope. Una prueba recorre la cadena entera (enriquecer, hornear, pulverizar,
  cortar, descompactar) y comprueba que ningún mineral bruto pasa de 4 lingotes, y que todo lo de Utilities se puede hacer
  desde cero.
- La recicladora mira la receta más barata que hace cada pieza, sea de mesa o de máquina, y devuelve `return-percent` (50, de 0
  a 75) de cada ingrediente, hacia abajo. Fabricar y reciclar pierde siempre. Las piezas baratas (placas,
  engranajes, circuitos y procesadores) gastan tan poco en las máquinas que solo dan chatarra; las carcasas y el motor sí
  devuelven material. Nueve piezas recicladas dan además un polvo de
  hierro (9 de chatarra).
- Al cargar, una receta que con otras daría una vuelta con ganancia se omite con el motivo `gain`. Ese control conoce las
  recetas de Utilities y las de horno, pero no las de la mesa de crafteo vanilla ni las de otros plugins.

## 3 bis. Transporte (fases 5A a 5D)

| Pieza | Nivel | Mueve | Receta |
|---|---|---|---|
| Tubería de objetos | T1 | Al instante | 2 lingotes de cobre + 1 panel de cristal, da 4 |
| Extractor | T1 | 16 cada 10 ticks (32 por segundo) | 1 tolva + 1 engranaje + 2 lingotes de cobre |
| Insertador | T1 | Lo que le llegue | 1 tolva + 1 placa de metal + 2 lingotes de cobre |
| Nodo de transferencia | T2 | 64 cada 10 ticks (128 por segundo) | 2 tolvas + 1 engranaje + 1 placa de metal + 1 circuito avanzado |
| Interruptor | T1 | — | 2 lingotes de cobre + 1 panel de cristal + 1 palanca + 1 redstone |
| Filtro avanzado | T2 | — | 4 papeles + 1 tolva + 1 circuito avanzado |
| Medidor de flujo | T1 | — | 2 lingotes de cobre + 1 panel de cristal + 1 circuito básico + 2 redstone |
| Conducto de fluidos | T2 | Al instante | 1 placa industrial + 2 lingotes de cobre + 2 paneles de cristal, da 4 |
| Conducto de experiencia | T2 | Al instante | 1 placa industrial + 1 lingote de oro + 2 lapislázulis + 2 paneles de cristal, da 4 |
| Conducto universal | T3 | Al instante; energía, 2 000 RE por tick | 1 cristal energético + 3 aleaciones conductoras + 2 placas industriales + 4 lingotes de cobre + 1 de oro + 2 lapislázulis + 4 cristales, da 4 |
| Válvula | T2 | Sin límite, o 100, 250, 500, 1 000 y 4 000 mB por segundo | 1 placa industrial + 2 lingotes de cobre + 1 panel de cristal + 1 palanca + 1 circuito básico |
| Puente de red | T2 | Lo que mueva quien da; energía, lo de un cable de su nivel | 2 placas industriales + 2 engranajes + 4 lingotes de cobre + 1 tolva + 1 circuito avanzado |
| Cable de señales | T2 | Señal en medio segundo como mucho | 2 alambres + 2 redstone + 1 panel de cristal, da 4 |
| Transmisor inalámbrico | T4 | Como el puente; hasta 8 receptores a 512 bloques | 1 carcasa avanzada + 1 circuito cuántico + 2 aleaciones de ender + 2 cristales energéticos |
| Receptor inalámbrico | T4 | Como el puente | 1 carcasa avanzada + 1 circuito cuántico + 1 aleación de ender + 1 cristal energético |
| Conector dimensional | T5, se hace en la mesa T4 | Como el puente; hasta 8, entre mundos | 2 carcasas avanzadas + 2 componentes dimensionales + 1 procesador cuántico + 2 cristales energéticos |
| Indexador | T4 | Al instante, al inventario; ve hasta 512 cofres (`indexer.max-chests`) | 1 carcasa avanzada + 1 circuito cuántico + 2 cristales energéticos + 4 cofres |

Un conducto deja pasar en cada empuje el `fluid-transfer` del nivel de quien da (`energy.yml`), como entre dos pegados: 250, 1 000, 4 000, 16 000 y
64 000 mB por cara. Cuatro universales cuestan más que cuatro de cada una de sus partes.

Una tolva mueve 2,5 por segundo. Las tuberías no gastan energía. `rate` se cambia en `blocks/extractor.yml` y `blocks/transfer_node.yml`.
Límites de serie: 300 extremos por jugador y 64 por chunk; tuberías, conductos, válvulas, interruptores y cables de señales cuentan con los cables; puentes,
enlaces e indexadores, con los extremos. Ninguno de los tres gasta energía: su precio es la receta.

**Almacenes (6A, `RPGRoll-Utilities-Storage`).** Ninguno gasta energía: su precio es la receta. Ninguna receta usa otro almacén, porque uno
lleno se perdería en la mesa; el cambio de un cofre por otro mejor se hace en el sitio y devuelve el viejo.

| Pieza | Nivel | Guarda | Receta |
|---|---|---|---|
| Cofre de hierro | T1 | 90 huecos | 1 cofre + 6 placas de metal |
| Cofre de oro | T2 | 135 huecos | 2 cofres + 1 carcasa industrial + 6 lingotes de oro |
| Cofre de diamante | T3 | 180 huecos | 3 cofres + 1 carcasa avanzada + 4 diamantes |
| Cofre avanzado | T4 | 270 huecos | 4 cofres + 2 carcasas avanzadas + 1 procesador + 4 diamantes |
| Cajón | T1 | 2 048 de un objeto | 1 cofre + 1 placa de metal + 4 tablones, da 2 |
| Cajón de cuatro | T2 | 1 024 de cada uno de cuatro | 4 cofres + 1 carcasa industrial + 4 placas de metal |
| Cajón compactador | T2 | 1 024 de la forma mayor, y se saca en tres | 1 cofre + 1 carcasa industrial + 2 pistones industriales + 1 circuito avanzado |
| Barril | T3 | 65 536 de un objeto | 2 barriles + 1 carcasa avanzada + 4 placas industriales |
| Controlador de cajones | T2 | Nada: une hasta 128 piezas a 16 bloques | 2 cofres + 1 carcasa industrial + 2 circuitos avanzados + 1 comparador |
| Tanque de experiencia | T2 | 256 000 mB: 12 800 puntos | 1 carcasa industrial + 4 placas industriales + 8 cristales + 2 esmeraldas |
| Papelera de objetos | T1 | Borra lo marcado | 1 carcasa básica + 4 lingotes de hierro + 1 cubo de lava |
| Papelera de fluidos | T1 | Borra hasta 1 000 mB por tick | Lo mismo + 1 cubo |
| Papelera de energía | T1 | Gasta hasta 10 000 RE por tick | Lo mismo que la de objetos + 4 redstone |

Límites de serie: 500 por jugador y 128 por chunk (`limits.storage-*`), aparte de los de las máquinas.

**Discos, terminal y monitor (6B).** Solo la unidad gasta energía: 8 RE por tick y 2 más por cada disco.

| Pieza | Nivel | Qué hace | Receta |
|---|---|---|---|
| Unidad de discos | T2 | Ocho discos | 2 cofres + 1 carcasa industrial + 2 circuitos avanzados + 2 componentes de celda |
| Terminal de almacén | T3 | Guarda y saca de toda la red; a 64 bloques, la inalámbrica | 1 carcasa avanzada + 2 circuitos avanzados + 2 componentes de celda + 4 paneles de cristal + 2 cofres |
| Terminal inalámbrica | T3 | La misma, en la mano | 2 circuitos avanzados + 1 procesador + 1 componente de celda + 2 perlas de ender + 1 panel de cristal |
| Transmisor de alcance | T3 | 64 bloques más a su alrededor | 1 carcasa industrial + 1 circuito avanzado + 2 bobinas + 2 perlas de ender |
| Monitor de almacén | T2 | Enseña cuánto hay de algo y da señal | 1 carcasa industrial + 1 circuito avanzado + 1 comparador + 2 paneles de cristal |

**Pedidos (6C).**

| Pieza | Nivel | Qué hace | Receta |
|---|---|---|---|
| Procesador de fabricación | T4 | Un pedido a la vez, con hasta 64 máquinas de su red | 2 carcasas avanzadas + 1 núcleo avanzado + 1 procesador cuántico + 4 fabricadores automáticos |

Hace 10 fabricaciones por segundo y gasta 50 RE en cada receta del juego (`orders.crafts-per-second` y `orders.craft-energy`); las de las mesas de Utilities
gastan lo suyo, y las máquinas trabajan a su paso y con su energía. No da nada que no se pueda hacer a mano: usa las mismas recetas, así que las cuentas de ganancia de
arriba valen igual. Ninguna receta de Storage ni de Utilities usa el procesador, para que uno con un pedido dentro no se pierda en una mesa.

## 4. Discos de almacenamiento

| Disco | Bytes | Tipos máx. |
|---|---:|---:|
| 1K | 1 024 | 63 |
| 4K | 4 096 | 63 |
| 16K | 16 384 | 63 |
| 64K | 65 536 | 63 |
| 256K | 262 144 | 63 |
| 1M | 1 048 576 | 63 |
| 4M | 4 194 304 | 63 |
| 16M | 16 777 216 | 63 |

Ocho objetos ocupan 1 byte, y cada objeto distinto, 8 más. Uno de 1K lleno de una sola cosa guarda 8 128. `bytes` se cambia en `blocks/disk_*.yml`; si se
baja, no se pierde nada: solo deja de entrar.

| Disco | Nivel de la mesa | Receta |
|---|---|---|
| 1K | T2 | 2 circuitos básicos + 1 componente de celda + 2 placas de metal + 4 redstone |
| 4K | T2 | 3 discos de 1K + 1 circuito avanzado + 1 componente de celda |
| 16K | T3 | 3 discos de 4K + 1 procesador + 1 cristal energético |
| 64K | T3 | 3 discos de 16K + 1 procesador avanzado + 1 cristal energético |
| 256K | T4 | 3 discos de 64K + 1 circuito cuántico + 4 silicios |
| 1M | T4 | 3 discos de 256K + 1 núcleo avanzado + 2 materiales densos |
| 4M | T4 | 3 discos de 1M + 1 procesador cuántico + 1 componente dimensional |
| 16M | T4 | 3 discos de 4M + 2 procesadores cuánticos + 2 cristales estabilizados |

Tres dan uno que guarda como cuatro. Solo vale de ingrediente uno que no guarda nada.

## 5. Transmutación (RV)

- RV es una unidad contable, no energía.
- Valor base: definido a mano para las materias primas.
- Valor derivado: la suma de las entradas de la receta más barata, multiplicada por 0,95. Así fabricar
  nunca crea valor.
- Conversión: 10 % de impuesto por defecto, límite diario de 1024 unidades por material y jugador, y
  consumo extra de RE por operación.
- Excluido por defecto:
  - llaves de crates, objetos de pago y monedas premium;
  - ítems administrativos y objetos de misiones;
  - artefactos únicos y recompensas exclusivas;
  - ítems de otros plugins sin autorización (cualquier PDC ajeno) y objetos con metadatos especiales;
  - máquinas con inventario, discos con datos, baterías cargadas y contenedores de criaturas.

## 6. Perfiles

`casual`, `equilibrado` (por defecto), `dificil`, `tecnologico` y `rpg`. Cada perfil es un archivo de
overrides en `profiles/`. Al aplicarlo se muestra la diferencia y se pide confirmación. No pisa valores
editados a mano sin `--force`.

## 7. Informes de balance (fase 14)

- Máquinas con producción por hora en el percentil 99.
- Redes saturadas.
- Recetas con valor de salida mayor que el de entrada.
- Ciclos de RV.
- Jugadores con más dispositivos de lo normal.
