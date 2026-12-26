# RPGRoll Machines: vehículos industriales — auditoría, arquitectura, viabilidad y diseño

Fecha: 2026-12-26 · Pide: Sack · Estado: **base (Utilities) y conducción (la mueve el servidor) decididas, prototipo V0 terminado; diseño aprobado por Sack el 2026-12-26**. **V1 (la Ligera) programada y probada en banco y cliente 26.3 el 2026-12-26**, sin publicar ni desplegar; resultados en `docs/vehicles/QA.md`. Plan de la V1: `docs/superpowers/plans/2026-12-26-vehiculos-v1-ligera.md`. El mismo día Sack amplió el encargo a 57 máquinas editables por YAML: manda el mapa `2026-12-26-maquinas-mapa.md`, y los otros cinco vehículos de este diseño quedan detrás.
Código auditado: `github/main` en `2f6c4ca1` (la copia local `E:\Dev\RPGRoll` va 142 commits por detrás).

Las cifras de equilibrio son valores iniciales propuestos y todas se configuran. Lo que no se ha probado en un cliente se
marca como **sin probar**.

## 1. Intención

Un jugador empieza con una perforadora pequeña, le cambia el taladro, el motor y las ruedas, y termina abriendo galerías con
maquinaria pesada. Los vehículos se conducen, excavan de verdad, gastan energía y cambian de aspecto con cada pieza.

**Sería un fracaso, aunque funcione, si:**
- son decorativos: el modelo se mueve pero no pica, no gasta o no cambia al ponerle piezas;
- duplican ítems, energía o vehículos, o los pierden en un corte;
- excavan en terreno protegido;
- bajan los TPS de main, que ya va justo;
- cambian o estropean las canteras, granjas, hornos y generadores que ya hay puestos.

**No objetivos de esta expansión:** combate entre vehículos, vehículos voladores o acuáticos, y excavar sin piloto (eso ya lo
hacen la Cantera y el Minero mecánico).

---

# FASE 1 — Auditoría

## 2. Qué hay hoy

Hay **dos productos llamados «Machines»**, y casi todo lo que pide la expansión está repartido entre ellos:

| | RPGRoll-Machines 1.1.17 | RPGRoll-Utilities 1.1.0 (+ Utilities-Machines) |
|---|---|---|
| Qué es | Hornos, generadores, cantera, pescadora, granja, leñadora | Energía, materiales, 41 máquinas, fluidos, tuberías |
| Depende de | Solo RPGRoll-Lib | RPGRoll-Lib; las expansiones, de la base |
| **Energía** | **No tiene** | RE: generadores, cables, baterías, estación de carga |
| Niveles tecnológicos | No | T1 a T5, con permiso por nivel |
| Materiales y mesas | Materiales vanilla e ítems de RPGRoll-Items | Unos 45 materiales (motor, circuitos, aleaciones…) y cuatro mesas |
| Guardado | YAML entero cada 10 s | SQLite o MySQL, por lotes, con diario de operaciones |
| Protección contra cortes | Básica | Probada con decenas de `docker kill` |
| Presupuesto por tick | 20 bloques por tick entre todas las canteras | Planificador con degradación |

**Conclusión:** RPGRoll-Machines **no tiene** sistema energético. El que hay que reutilizar es el de RPGRoll-Utilities.

## 3. Qué se reutiliza

| Pieza existente | Dónde | Para qué sirve aquí |
|---|---|---|
| `MachineBreakEvent` | Lib | Romper bloques a nombre del piloto. Ya lo entienden protecciones, CoreProtect, menas de Items, lucky blocks, muebles y trampas |
| `Protection.canBreak` | Lib | Preguntar sin romper (WorldGuard, GriefPrevention, gremios, mazmorras) |
| Captura de ítems al picar | `QuarryWorker` | Recoger lo que otros plugins sueltan al romper. Es una clase propia de la cantera: se copia el método, no se toca |
| Reglas de qué no se pica | `QuarryWorker.skip` | Irrompibles, líquidos y todo bloque con inventario o datos |
| `mining-tier` | RPGRoll-Items | Qué menas especiales puede picar cada taladro |
| `ChargeableItems`, red de cables, `EnergySpec` | Utilities | Baterías intercambiables y recarga |
| `blocks/*.yml`, `recipes.yml`, mesas | Utilities | Recetas y estaciones, sin economía nueva |
| `DeviceType` | Utilities | El muelle (carga y descarga) como un dispositivo más |
| `InventoryGUI`, `MenuSkin`, `LangManager` | Lib | Menús dibujados e idiomas es/en/pt_BR |
| `ModuleAssetSync`, SackResourcePack | Lib | Repartir modelos y texturas |
| Montura con `ArmorStand` marcador | Furniture | Referencia de asiento ya probada |
| `RPGCharacters` | Lib | Requisito opcional de nivel de Minero |

## 4. Incompatibilidades y huecos encontrados

1. **Versión.** Pides Java 1.21, pero todo el repositorio compila contra Paper 26.1.1 y declara `api-version: "26.1.1"`: estos jars no
   cargan en un servidor 1.21. Main usa 26.1.2. *Propuesta:* seguir en 26.1+. Bajar a 1.21 obligaría a rehacer también la Lib y Utilities.
2. **Solo Java.** El encargo original pedía también Bedrock; Sack lo retiró el 2026-12-26. No se diseña, modela ni prueba nada para Bedrock.
3. **`UtilitiesApi` no da acceso a la base de datos.** Deja registrar migraciones, pero no leer ni escribir. Hay que añadirle un método de
   transacción. Es un cambio pequeño que no rompe nada.
4. **`DeviceType` es para bloques fijos.** Un vehículo no puede ser un dispositivo; necesita su propio servicio.
5. **YAML entero cada 10 s** (como la cantera) no vale para inventarios de vehículos: se perderían o duplicarían ítems en un corte.
6. **Nada en el repositorio conduce todavía.** No hay código de conducción, colisión de cuerpos grandes ni ruedas que reutilizar.
7. **Rendimiento de main.** Hay notas de unos 10 TPS con tres jugadores, sin causa cerrada. Los topes de la sección 13 son por eso estrictos.

---

# FASE 2 — Arquitectura

## 5. Dónde vive: alternativas

| | A. Módulo nuevo sobre Utilities **(recomendada)** | B. Dentro de RPGRoll-Machines, con energía propia | C. Dentro de RPGRoll-Machines, con Utilities opcional |
|---|---|---|---|
| Energía | RE, la que existe | Una segunda energía | RE si está Utilities; si no, combustible |
| Materiales, niveles, mesas | Los que hay | Hay que crearlos | Dos juegos de recetas |
| Guardado seguro | El que hay | Hay que hacerlo | Hay que hacerlo |
| Riesgo para lo ya vendido | Ninguno: jar aparte | El jar de Machines crece mucho | Igual que B |
| Qué necesita el comprador | Lib + Utilities + Vehículos | Lib + Machines | Lib + Machines |
| Contra | Pide un plugin de pago más | Va contra «no crear otro sistema incompatible» | Todo se prueba dos veces |

**Recomendación: A**, un módulo `machines-vehicles` (nombre de venta por decidir, por ejemplo «RPGRoll-Machines: Vehículos»). En el juego se
ve como parte de Machines. RPGRoll-Machines **no se modifica ni pierde nada**. Cada uno lleva su propio
tope de bloques por tick: compartirlo obligaría a tocar Machines. Con los dos al máximo salen 28 por tick (20 de canteras y 8 de vehículos).

## 6. Piezas del sistema

```
vehicles/*.yml   modules/*.yml   scanners.yml   environments.yml      (definiciones)
        \            |               /
         VehicleCatalog  ── valida ranuras, compatibilidad y modelos al cargar
                |
         VehicleService ── vehículos activos, dueño, límites, aparición y retirada
          |       |        |          |            |
     DriveMode  DrillHead  Power   Cargo       VehicleBody
     libre o    frontal o  RE y    ítems y     raíz + piezas visibles,
     bloques    área       calor   filtro      luces, sonido, animación
          \       |        |          |            |
           VehicleTick ── una sola tarea para todos, con presupuesto
                |
         VehicleStore ── base de datos de Utilities (la verdad está aquí, no en la entidad)
```

- `DriveMode` y `DrillHead` son interfaces con dos implementaciones cada una. Cada vehículo dice en su YAML cuál es la principal y, si tiene,
  la secundaria.
- **Las matemáticas van separadas de Bukkit** (conducción, calor, consumo, compatibilidad, reparto del presupuesto) para probarlas sin servidor.
- **La base de datos manda.** Las entidades no se guardan con el mundo: se crean al cargar el chunk y se quitan al descargarlo. Así una entidad
  repetida, un chunk restaurado o un `/kill` no crean ni borran vehículos.

**Vehículo nuevo sin tocar el núcleo:** un YAML en `vehicles/` más sus modelos en el paquete. Lo mismo para un módulo. Solo hace falta código si
trae una mecánica que no existe (por ejemplo, volar).

```yaml
# vehicles/perforadora_ligera.yml
tier: 1
drive: {primary: free, secondary: grid}
size: {width: 1.5, height: 1.9, length: 3.1}
weight: 1200
speed: {forward: 6.0, reverse: 2.5, acceleration: 3.0, turn: 90}   # bloques/s y grados/s
tunnel: {width: 2, height: 2}
storage: 18
slots:
  front:  {at: [0, 0.8, 1.0],  accepts: [drill],           size: small}
  motion: {at: [0, 0, 0],      accepts: [wheels, tracks],  size: small}
  top:    {at: [0, 1.9, -0.2], accepts: [light, scanner]}
  # motor, energía, almacén, refrigeración, laterales y accesorio siguen igual
default-modules: {front: taladro_ligero, motion: ruedas_ligeras}
```

## 7. Datos y seguridad contra duplicados

Tablas: `mv_vehicle` (id, tipo, dueño, mundo y posición o «guardado como ítem», energía, calor, estado), `mv_module` (vehículo, ranura, módulo,
nivel, desgaste) y `mv_cargo` (vehículo, ranura, ítem).

| Riesgo | Defensa |
|---|---|
| Copiar el ítem del vehículo | El ítem solo lleva un UUID. Colocarlo es un `UPDATE … WHERE world IS NULL`: la segunda copia no toca ninguna fila y se rechaza |
| Corte tras picar: el mundo recupera el bloque y el mineral sigue en la bodega | Registro de bloques picados desde el último guardado del mundo; al arrancar, los que hayan vuelto se vacían sin dar nada |
| Dos jugadores con la bodega abierta | Un solo inventario por vehículo, abierto por referencia. No se excava ni se cambia un módulo con él abierto |
| Descargar en el muelle justo en un corte | Vehículo y muelle se guardan en la misma transacción |
| Quitar un módulo de almacén lleno | No se deja quitar hasta que quepa lo de dentro |
| Desconectarse o morir conduciendo | El piloto se baja antes de guardarse; el vehículo se queda frenado en su sitio |
| Teletransportes y cambios de mundo montado | El piloto viaja y el vehículo se queda. Entre mundos, solo como ítem o por el muelle |

Dueño, lista de confianza y permiso por nivel, como en Utilities. Un vehículo ajeno no se abre, no se monta, no se empuja ni se rompe.

---

# FASE 3 — Viabilidad

## 8. Conducción: tres formas de hacerlo

| | 1. La mueve el servidor **(recomendada)** | 2. Montura invisible (caballo) | 3. Bote o vagoneta |
|---|---|---|---|
| Cómo | El servidor lee W/A/S/D y mueve la raíz cada tick | El cliente mueve la montura | El cliente mueve el bote |
| Respuesta | Llega con el ping del jugador; la entidad suaviza el movimiento | Inmediata | Inmediata |
| Se siente como | Un vehículo: acelera, pesa, gira con radio propio | Un caballo: va hacia donde miras | Un bote |
| Tamaño y pendientes | Los que queramos | Limitados a la caja de un animal | Limitados al bote |
| Trampas | El cliente solo manda teclas | Hay que validar posiciones | Hay que validar posiciones |
| Modo por bloques | Mismo sistema | No sirve | No sirve |

Comprobado: Paper 26.1.1 tiene `PlayerInputEvent`, `Player#getCurrentInput`, teletransporte que conserva pasajeros, duración de teletransporte en
los `Display` y `World#hasCollisionsIn`.

**Decidido el 2026-12-26: la 1, la mueve el servidor.** El prototipo comparó la 1 y la 2 en el cliente Java:

| | 1. La mueve el servidor | 2. Montura invisible |
|---|---|---|
| Choque | Con el tamaño del vehículo | Para sentar al piloto en la cabina hay que encoger el caballo: la caja queda en 0,4 bloques y la carrocería se mete en la pared |
| Pantalla | Limpia | Salen los corazones y la barra de salto del caballo |
| Primera persona | Se ve por la ventana, con el taladro delante | Pegado a la pared, la cabina entra en la roca y la pantalla queda negra |
| Respuesta | Acelera poco a poco y arrastra el ping | Inmediata |

## 9. Los dos modos de movimiento

**Libre.** Velocidad, giro y pendiente se calculan en el servidor. El choque se comprueba con 6 a 12 cajas pequeñas a lo largo del cuerpo, solo si
se mueve. Sube escalones de un bloque (la suspensión mejora esto), cae con gravedad e inclina la carrocería según el suelo.

**Por bloques.** El vehículo se alinea a los ejes y avanza de casilla en casilla: comprueba la sección de delante, la pica dentro de su
presupuesto y, cuando está libre, se desliza un bloque. Mirar arriba o abajo elige subir o bajar en rampa.

**Límite real:** un vehículo de diez bloques no gira dentro de su propio túnel. Para cambiar de dirección excava antes una cámara de giro, y el
panel dice cuánto le falta. No atraviesa paredes para disimularlo.

## 10. Modelos, piezas y animaciones

Una entidad raíz lleva como pasajeros las piezas (`ItemDisplay`) y al piloto. Viajan juntas en un solo movimiento, y **cambiar un módulo es cambiar
el modelo de esa pieza**: se ve al momento y no hay que hacer un modelo por combinación.

| Animación | Cómo |
|---|---|
| Taladro y ruedas que giran | Rotación interpolada por el cliente, una orden cada medio segundo |
| Orugas | Dos texturas: parada y en marcha |
| Vibración, calor, luces, humo | Transformación, modelo y partículas |
| Descarga | Compuerta y partículas |

Límites comprobados: un modelo de ítem no pasa de 3×3×3 bloques, así que los grandes se escalan o se parten; los modelos no tienen colisión, así que
**otros jugadores atraviesan la carrocería** (se puede tapar en parte con una caja sólida en el centro). Por vehículo salen entre 8 y 14 entidades
visibles. En el banco de Utilities, enseñar 1 100 modelos quietos costó 0,62 ms por tick.

**Motores de modelos** (BetterModel, FreeMinecraftModels): descartados como base, porque un modelo entero complica cambiar piezas y añade otra
dependencia. **ItemsAdder, Oraxen y Nexo:** no hacen falta. Cada pieza es un `item_model` configurable, así que quien los use puede poner su id.

## 11. Excavación segura

Por cada bloque: ¿es picable? → ¿el taladro tiene potencia? → ¿hay energía y sitio? → `MachineBreakEvent` a nombre del piloto → drops a la bodega.

- **Nunca:** irrompibles, bloques con inventario o datos, dispositivos de Utilities, lucky blocks, muebles, trampas y la lista `deny`.
- **Líquidos:** no se absorben. Agua o lava en la sección para el modo por bloques, salvo con el módulo Sellador, que gasta piedra de la bodega.
- **Topes:** por vehículo y por tick entre todos los vehículos, aparte del que ya tienen las canteras. Con la bodega llena se para; también se puede elegir tirar la basura.
- **Nunca carga ni genera chunks:** si delante no hay chunk, espera.
- **Experiencia y misiones:** el oficio Minero, las misiones y el pase ya ignoran lo que pica una máquina. Se mantiene igual.

---

# FASE 4 — Diseño

## 12. Catálogo

![Catálogo](vehiculos/catalogo.png)

Concepto dibujado con código propio, sin copiar ningún vehículo. Las proporciones del dibujo no están a escala entre sí. **La imagen de referencia
no llegó con el mensaje**, solo el texto; si la vuelves a adjuntar, ajusto las siluetas.

| | Ligera | Industrial | Pesada | Excavadora | Explorador | Especializada |
|---|---:|---:|---:|---:|---:|---:|
| Nivel tecnológico | 1 | 2 | 3 | 3 | 2 | 4 |
| Modo principal | Libre | Libre | Bloques | Bloques | Libre | Bloques |
| Modo secundario | Bloques | Bloques | Libre, lento | Libre, lento | — | Libre |
| Velocidad (bloques/s) | 6 | 5 | 2,5 | 1,8 | 9 | 4 |
| Excava (ancho × alto) | 2×2 | 3×3 | 5×5 | 7×5 | 1×2, auxiliar | 3×3 |
| Picado (bloques/s) | 4 | 8 | 20 | 30 | 1 | 16 |
| Dureza máxima | 3 | 5 | 50 | 5 | 3 | 50 y menas raras |
| Bodega (pilas) | 18 | 36 | 72 | 144 | 54 | 72 |
| Batería (RE) | 200 000 | 600 000 | 2 000 000 | 3 000 000 | 400 000 | 4 000 000 |
| Conducir (RE/tick) | 4 | 8 | 20 | 24 | 8 | 20 |
| Resistencia | 200 | 400 | 1 000 | 900 | 350 | 800 |
| Dirección | Horizontal | + rampa | + rampa | + rampa | — | + vertical |
| Asientos | 1 | 1 | 2 | 2 | 2 | 1 |

- **Dureza:** 3 llega a la pizarra profunda y a las menas normales; 5, a las menas de pizarra profunda; 50, a la obsidiana.
- **Energía por bloque:** 250 RE la piedra, en proporción a la dureza, con tope de 12 veces. La Ligera saca unos 800 bloques por batería. Un carbón
  en el generador da 32 000 RE, unos 128 bloques.
- **Frente a la Cantera** (1 a 8 bloques/s, sola, gratis y dentro de un claim): el vehículo es más rápido, pero pide piloto y energía.
- **Descenso vertical:** solo la Especializada, con cabrestante. Diagonal quiere decir rampa de un bloque por casilla.

## 13. Módulos

![Módulos](vehiculos/modular.png)

| Ranura | Módulos | ¿Se ve? | Qué cambia |
|---|---|---|---|
| Frontal | Taladro ligero, industrial, gran diámetro, de precisión, de cristal; tambor de corte | Sí | Potencia, velocidad, sección, consumo |
| Motor | Eléctrico, industrial, de alto par, cuántico | Sí: capó y escapes | Velocidad, aceleración, peso que mueve |
| Energía | Batería básica, industrial, avanzada, estabilizada | Sí: celdas con nivel de carga | Capacidad; se cambia por otra cargada |
| Movimiento | Ruedas, ruedas todoterreno, orugas, orugas reforzadas | Sí | Velocidad, pendientes, terreno difícil |
| Almacén | Cajón, contenedor, contenedor doble | Sí: se ve lleno | Pilas |
| Refrigeración | Radiador, ventiladores, circuito líquido, criogénica | Sí | Calor que evacúa |
| Superior | Faros, torre de luz, escáner | Sí | Luz y detección |
| Laterales (2) | Blindaje, depósitos, brazos, taladros auxiliares | Sí | Resistencia, energía, alcance |
| Accesorio | Trituradora, sellador, filtro de basura, cabrestante, soporte vital | Algunos | Función nueva |
| Chasis | Refuerzo | Sí: placas | Resistencia y peso máximo |

**Compatibilidad.** Cada ranura dice qué tipos y qué tamaño (`small`, `medium`, `large`) admite. Cada módulo pide nivel tecnológico, peso y, a veces,
otro módulo: el taladro de cristal exige circuito líquido. Si no encaja, el menú dice el motivo y no gasta nada. Cuatro ejemplos:

| | Ligera | Industrial | Pesada | Excavadora | Explorador | Especializada |
|---|:-:|:-:|:-:|:-:|:-:|:-:|
| Orugas | ✔ | ✔ | De serie | De serie | — | De serie |
| Taladro de gran diámetro | — | — | ✔ | — | — | — |
| Taladros auxiliares | — | ✔ | ✔ | — | — | ✔ |
| Escáner avanzado | — | ✔ | ✔ | ✔ | ✔ | ✔ |

**Niveles 1 a 5** en motor, taladro, batería y refrigeración: ×1,00 · ×1,25 · ×1,50 · ×1,80 · ×2,15. Un taladro más rápido también gasta y calienta más,
así que subir solo uno no compensa. El nivel se queda en el módulo al desmontarlo.

**Calor (0 a 100).** Sube al picar según la dureza y baja con el tiempo. A 80 pica a la mitad y echa humo; a 100 se bloquea hasta bajar a 60.
**Desgaste.** El taladro pierde filo y la estructura se daña con lava y golpes. Se repara con materiales. A cero no se destruye: queda averiado.

## 14. Escáner y entornos

| Escáner | Radio | Dice | Coste |
|---|---:|---|---:|
| Básico | 12 | Hay mineral común y hacia dónde (ocho direcciones) | 2 000 RE |
| Industrial | 20 | + qué mineral y si está arriba o abajo | 6 000 RE |
| Avanzado | 28 | + profundidad aproximada, rareza y menas de RPGRoll-Items | 15 000 RE |

Un pulso cada 15 s como mínimo. Da **como mucho tres vetas**, con dirección aproximada, y nunca coordenadas ni contornos. No carga chunks y reparte
la búsqueda en varios ticks. Las menas de RPGRoll-Items piden que ese plugin diga cuáles son; si no está, se omiten.

`environments.yml` pone requisitos por mundo o dimensión: temperatura, luz, blindaje y protección ambiental. De fábrica, el Nether calienta el doble y
pide circuito líquido para excavar, y el End pide soporte vital. Sin el requisito el vehículo se mueve, pero avisa y pierde rendimiento o resistencia.

## 15. Progresión y recetas

| Nivel | Mesa de Utilities | Desbloquea |
|---|---|---|
| 1 Básica | Mesa tecnológica básica (`station_tech_basic`) | Ligera, ruedas, batería básica, radiador, faros |
| 2 Industrial | Mesa industrial (`station_industrial`) | Industrial, Explorador, orugas, escáner básico, contenedor |
| 3 Avanzada | Mesa avanzada (`station_advanced`) | Pesada, Excavadora, circuito líquido, trituradora, blindaje |
| 4 Experimental | Mesa cuántica (`station_quantum`) | Especializada, taladro de cristal, criogénica, escáner avanzado |

Se fabrica con materiales que ya existen en Utilities; no se añade ninguna moneda ni material. Un servidor puede exigir además nivel de Minero.

| Vehículo | Receta inicial |
|---|---|
| Ligera | 2 carcasas básicas, 4 bobinas, 8 placas de metal, 6 engranajes, 2 circuitos básicos |
| Industrial | 1 Ligera, 2 carcasas industriales, 2 motores, 8 placas industriales, 2 circuitos avanzados |
| Explorador | 1 Ligera, 1 carcasa industrial, 2 motores, 2 circuitos avanzados, 4 componentes electrónicos |
| Pesada | 1 Industrial, 4 carcasas avanzadas, 4 motores, 16 aleaciones reforzadas, 2 procesadores |
| Excavadora | 1 Industrial, 6 carcasas avanzadas, 6 pistones industriales, 24 placas industriales, 2 procesadores |
| Especializada | 1 Pesada, 1 núcleo avanzado, 2 procesadores cuánticos, 2 componentes dimensionales |

Fabricar el siguiente **gasta el anterior**, y antes hay que vaciarlo y quitarle los módulos. Cada receta usa solo materiales de su nivel o de uno
menor (comprobado en `materials.yml`), y una prueba lo vigilará.

## 16. Manejo e interfaz

| Acción | Control |
|---|---|
| Acelerar, frenar, girar | W/S, A/D (o girar con la mirada, a elegir en el panel) |
| Perforar | Espacio enciende y apaga el taladro, también desde el panel (pedido por Sack el 2026-12-26 tras probarla) |
| Nitro | Ctrl mantenido, si lleva el módulo (pedido el mismo día) |
| Subir o bajar la rampa | Mirar arriba o abajo |
| Abrir el panel | Clic izquierdo al aire o F; clic derecho desde fuera |
| Bajarse | Mayús |

Nada exige escribir comandos.

Conduciendo, una línea sobre la barra rápida: `⚡ 72 % · 🌡 41 · 📦 11/18 · 4,8 b/s · Y −32`. Los avisos (sin energía, atascado, lleno, zona
protegida) salen ahí, con sonido y sin llenar el chat.

```
┌────────────── PERFORADORA LIGERA · T1 ──────────────┐
│  [vehículo]   Energía ▮▮▮▮▮▮▯▯   Calor ▮▮▮▯▯▯▯▯      │
│   en marcha   Estado  ▮▮▮▮▮▮▮▯   Bodega 11/18        │
│                                                     │
│  [Bodega] [Módulos] [Mejoras] [Diagnóstico] [Ajustes]│
└─────────────────────────────────────────────────────┘
```

Seis menús, **todos con fondo dibujado** y con versión de cofre normal para quien no tenga el paquete: panel, bodega, módulos, mejoras, diagnóstico
y ajustes. El de módulos coloca las ranuras sobre la silueta del vehículo.

**Muelle:** dispositivo de Utilities que se conecta a los cables. Con un vehículo al lado lo recarga y lo descarga hacia un cofre, un barril o las
tuberías. También devuelve los vehículos perdidos.

## 17. Límites y rendimiento

| Tope inicial | Valor |
|---|---:|
| Vehículos fuera por jugador | 2 (más con permiso) |
| Vehículos por chunk | 4 |
| Bloques por tick, un vehículo | 2 |
| Bloques por tick, todos los vehículos | 8 |
| Vehículo sin usar 14 días | Pasa al muelle del dueño, con todo dentro; no se borra |

- Una sola tarea para todos. Aparcado no trabaja: solo existe si el chunk está cargado.
- Las protecciones se preguntan por cada bloque que se rompe; los avisos se agrupan.
- **Criterio para aceptarlo, medido en banco:** 20 vehículos excavando a la vez suben el tick 2 ms de media como mucho, y 100 aparcados, 0,7 ms.
- Si el servidor baja de 18 TPS, primero se quitan partículas y animaciones, y después se reduce el picado. La conducción es lo último.

---

# FASES 5 y 6 — Implementación y pruebas

## 18. Orden de trabajo

Cada fase termina con algo que se puede jugar, probado en el cliente Java.

| Fase | Contenido | Se acepta si |
|---|---|---|
| **V0. Prototipo desechable** | Ligera sin guardar: conducir de las dos formas, picar de frente, cambiar taladro y ruedas | Eliges con cuál se queda después de conducirlas |
| V1. Ligera completa | Modo libre, energía RE, bodega, tres ranuras, base de datos, límites, protección, muelle básico, y panel, bodega y módulos dibujados | Diez cortes sin perder ni duplicar nada |
| V2. Túneles | Modo por bloques, Industrial, rampas, cámara de giro, líquidos | Túnel de 200 bloques sin entrar en terreno ajeno |
| V3. Módulos | Todas las ranuras, niveles, calor, desgaste y los otros tres menús dibujados | Cada módulo se ve y cambia sus números |
| V4. Explorador | Escáner, luces, entornos | El escáner no permite localizar un bloque exacto |
| V5. Maquinaria pesada | Pesada y Excavadora, dos asientos, trituradora | Se cumple el criterio de carga |
| V6. Experimental | Especializada, taladros especiales, descenso vertical | Progresión completa sin comandos |
| V7. Cierre | Equilibrio, docs en tres idiomas, tienda | Lista de pruebas entera en verde |

## 19. Pruebas

- **Unitarias:** conducción, calor, consumo, compatibilidad, presupuesto, escáner y recetas alcanzables.
- **Banco con bots:** dos jugadores en un vehículo, vehículo ajeno, regiones, bodega llena, desconexión, muerte y teletransporte montado.
- **Cortes:** `docker kill` mientras pica, descarga, cambia un módulo y se coloca; se cuentan ítems y energía.
- **Clientes reales:** Java 26.x. Un bot no ve modelos ni nota la conducción.
- **Trampas a propósito:** ítem copiado, vehículo en portal, pistones, vallas, chunks sin cargar y borde del mundo.
- **Carga:** 20 excavando y 100 aparcados, comparados con el mismo mundo vacío.

## 20. Decisiones

**Tuyas:**
1. **Base del sistema** (sección 5): **decidido por Sack el 2026-12-26: módulo nuevo sobre Utilities**, con su energía RE. RPGRoll-Machines no se toca.
2. **Versión** (sección 4): seguir en Paper 26.1+ y no dar soporte a 1.21. Es lo que haré si no dices otra cosa.
3. **Conducción** (sección 8): **decidido por Sack el 2026-12-26: la mueve el servidor.**

**Mías, corrígelas si no encajan:** la base de datos manda sobre las entidades; los vehículos nunca se destruyen; fabricar el siguiente gasta el
anterior; dentro del Nether hace falta refrigeración; el escáner da tres vetas como mucho; los jugadores atraviesan la carrocería; y todas las cifras.

## Fuentes

- Paper: firmas comprobadas en `paper-api-26.1.1.build.29-alpha.jar`.
- Mediciones de Utilities: `docs/utilities/QA.md`.
