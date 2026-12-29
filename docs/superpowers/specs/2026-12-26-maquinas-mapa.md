# Las 57 máquinas: mapa por entregas

Fecha: 2026-12-26 · Pide: Sack · Estado: **entregas 1 a 5 programadas**; las demás, por orden («sigue con las demás máquinas»).

Cada máquina y cada módulo es un YAML (`docs/vehicles/YAML.md`). Lo caro no es una máquina, sino una **forma de trabajar** nueva: con ella hecha,
las máquinas que la comparten solo necesitan su YAML, sus modelos y sus recetas. Por eso el orden va por formas de trabajar.

## Entrega 1 — Movimiento de tierras (12) · hecha

Formas nuevas: quitar por delante o por detrás, rellenar, brazo con cabezales, compactar. Aplanadora, excavadora hidráulica, miniexcavadora, cargadora
frontal, retroexcavadora, motoniveladora, compactadora, rodillo vibratorio, zanjadora, dragalina, excavadora de ruedas y de orugas.

## Entrega 2 — Forestal y demolición (9) · hecha

Forma nueva: **talar**, el árbol entero y replantar. Lo demás ya existía: brazo, cabezales y listas `only`.

- Forestal: taladora industrial, procesadora forestal, trituradora de madera, desbrozadora, excavadora forestal, autocargador, arrastrador.
- Infraestructura: máquina de demolición, cortadora de concreto.

## Entrega 3 — Transporte (10 y una vagoneta) · hecha

Formas nuevas: **volcar** (soltar la bodega donde se apunta o en un cofre), **líquidos** (depósito que llena y vacía con la red de fluidos de
Utilities), **remolque** (enganchar otro vehículo) y **contenedores** (coger un cofre con lo de dentro).

- Volcar: camión minero, dumper articulado, vehículo minero de carga, transportador subterráneo.
- Líquidos: camión cisterna.
- Remolque: tractor industrial, transportador de carga.
- Contenedores: carretilla elevadora, manipulador telescópico.
- Vías: tren minero, con su vagoneta. Usa los raíles del juego.

## Entrega 4 — Elevación (8) · hecha

Reutiliza el brazo y los contenedores. Forma nueva: **izar** (mover bloques o contenedores colgados, con un solo dueño en cada momento para no duplicar).

- Grúa móvil, grúa de orugas, brazo articulado, manipulador industrial, cabrestante, plataforma elevadora.
- Fijas: grúa torre y grúa pórtico. No se conducen: son un puesto de mando.
- De paso salieron otras dos formas: **tirar** con un cable (cabrestante) y **subir** al piloto (plataforma).

## Entrega 5 — Infraestructura (8) · hecha

Forma nueva: **colocar** (poner bloques de la bodega siguiendo un ancho y una altura). De paso salieron **verter**, **amasar** y **nivelar a una cota**.

- Pavimentadora, máquina de colocación de bloques, máquina de colocación de tuberías, niveladora láser, bomba de concreto, mezcladora de concreto,
  perforadora de pilotes, zanjadora industrial.

## Entrega 6 — Procesamiento (10) · hecha

Forma nueva: **procesar** (recetas de entrada y salida con energía, aparcada). Usan **las mismas recetas** que las máquinas fijas de Utilities, por decisión
de Sack (2026-12-27). De paso salieron **clasificar**, las cintas de entrada y salida y trabajar sin piloto.

- Trituradora de mandíbula, trituradora de impacto, molino industrial, criba vibratoria, lavadora, separadora magnética, separadora centrífuga, fundidora
  móvil, planta de refinación, clasificadora automática.

## Propuesta — Carreteras y coches · diseño escrito

El diseño está en `2026-12-28-carreteras-y-coches-design.md`, aprobado por Sack el 2026-12-28.

Idea de Sack (2026-12-27): si se asfalta, hacen falta el asfalto, las carreteras y, por tanto, coches. La pavimentadora ya pone cualquier bloque macizo.

- **Asfalto:** un bloque propio, su receta y su planta o su mezcla; una regla de asfaltar y otra que pinte las líneas.
- **Carreteras:** que rodar por ellas se note, en velocidad y en consumo.
- **Coches:** utilitario, camioneta, deportivo, furgoneta. Se conducen como las máquinas de ruedas, pero necesitan más de un asiento.

Antes hay que decidir: si el asfalto es un bloque del juego (gratis para el servidor) o uno de Utilities (con textura propia, pero más caro por
kilómetro), si los coches van en este módulo o en otro a la venta, y si esto va antes o después del procesamiento.

## Los trabajadores usan las máquinas

Idea de Sack (2026-12-27): que los trabajadores de RPGRoll-Workers puedan usar esta maquinaria.

### Hecho: atender plantas (2026-12-27)

Un oficio nuevo, el maquinista, que lleva material a las plantas, las enciende y las vacía. Lo decidido, y por qué:

- **Vive en Vehicles.** Lo registra con `WorkersAPI.registerBehavior`; Workers no cambia y sigue siendo opcional.
- **No lleva nada encima.** Va al cofre, enseña en la mano un dibujo de lo que cogerá, camina a la máquina y es al llegar cuando lo del cofre pasa a ella
  de una vez, por el mismo camino que las cintas. El inventario de un trabajador solo guarda material y cantidad: perdería los ítems de
  Utilities, y un corte a medio viaje perdería o duplicaría la carga.
- **Trabaja con los permisos de quien lo contrató,** conectado o no. Los cofres los elige un jugador, y ahí se pregunta a las protecciones.
- **La energía la paga la máquina.** Un viaje es de una sola máquina, y dos maquinistas no hacen el mismo.

### Hecho: conducir la perforadora (2026-12-28)

Un oficio nuevo, el perforista. Lo decidido, y por qué:

- **La ruta es fija, no se busca.** Galerías que salen en abanico de donde está aparcada (`drive/Fan`). Vuelve marcha atrás por el túnel que abrió, así que
  siempre hay camino, y tras un corte basta con saber por qué punto va. Buscar caminos libres costaría más y podría perder la máquina.
- **El encargo es de la máquina, no del trabajador:** zona, altura y galería, en su misma fila. Otro perforista puede seguirlo.
- **Va aparte de la conducción de los jugadores** (`vehicle/Autopilot`): comparte el movimiento, la excavación y los permisos, y no toca el resto.
- **Solo con el jefe conectado.** La rotura se anuncia en su nombre; sin jugador, las protecciones no pueden decidir. La cantera de Machines hace lo mismo.
- **Va sentado sin ser pasajero:** se le lleva a la cabina en cada tick. Así su cuerpo con skin, que lo pone Workers, también se ve dentro.

### Hecho: conducir la taladora (2026-12-28)

Otro oficio, el talador, con el mismo encargo, menú y piloto que el perforista. Lo propio:

- **Aquí la ruta sí se busca** (`drive/Flood`): se extiende desde la máquina, unos cuantos sitios por tick, hasta el árbol más cercano al que se llega. Una
  sola búsqueda dice a la vez cuál toca y por dónde. Volver a casa es otra búsqueda, así que no depende del camino de ida.
- **Los árboles cuentan como paso libre** en la ruta, porque los tala; los que no son suyos y todo lo demás, como pared.
- **Primero se mira la zona y se apuntan los troncos de árboles de verdad** (`vehicle/Woods`), y solo se tala lo apuntado: así no toca una casa. No se
  guarda: tras un corte se vuelve a mirar.

### Hecho: conducir la excavadora (2026-12-28)

El tercer oficio, el excavador, con el mismo encargo, menú y piloto. Lo propio:

- **Baja al hoyo en vez de cavar desde el borde.** Desde arriba el brazo solo alcanza unos bloques de hondo y no llega al centro. Por capas de un bloque
  siempre puede subir de una a otra, y la rampa del centro (`drive/Quarry`) la deja salir del fondo.
- **Antes de cada capa se comprueba la vuelta:** recorre desde casa el hoyo como quedará sin esa capa y solo cava desde los sitios a los que se llega. Sin
  eso, lo que se deja (agua, lava, lo protegido) la acababa dejando en una isla.
- **El camino se busca como el del talador.** Lo común a los dos está en `vehicle/Rover`; lo de los árboles, en `Woods`, y lo del hoyo, en `Pit`.
- **El brazo se apunta sin mirada:** el piloto pone el bloque y la cara, y la palada es la misma que la de un jugador.
- **Se guarda cuántas capas lleva, y nada más.** Tras un corte se vuelve a mirar la capa en la que iba.
- **Se pregunta el permiso antes de cada palada**, y otra vez al romper.

### Hecho: carreteras y coches (2026-12-28)

El diseño está en `2026-12-28-carreteras-y-coches-design.md`. Lo que se decidió al hacerlo:

- **El tope es 20 bloques por segundo**, un bloque por tick. En el cliente va igual de liso que a 14, y así nunca se salta un bloque al chocar.
- **Una raya es una sola pieza cada 16 bloques**, que el servidor estira y tiñe. Se guarda con el mundo y no en la base.
- **El suelo manda:** lo pintado se borra al romper, empujar o volar su bloque, y se revisa al cargar el chunk.

### Falta: más pilotos · sin fecha

La dragalina y la retroexcavadora, y las que talan con un brazo.

## Sistemas

| Sistema | Hoy | Cuándo |
|---|---|---|
| Piezas intercambiables: taladros, brazos, ruedas, orugas, cucharones, accesorios | Hecho, 15 ranuras y 166 módulos | Entrega 1 |
| Mejoras internas: motor, batería, almacén, refrigeración | Hecho | Entrega 1 |
| Energía y combustible | RE, placa solar, diésel con carbón, biomasa y combustibles líquidos | Hecho |
| Operador | Hecho: un jugador | Acompañantes en los coches: hecho |
| Progresión tecnológica | Niveles 1 a 5 y recetas en las mesas de Utilities | Ajustar con las entregas |
| Estaciones de fabricación | Las mesas de Utilities | Una mesa propia, si hace falta |
| Estaciones de servicio | El muelle: recarga y vacía | Reparación, con el desgaste |
| Desgaste, mantenimiento y reparación | No | Sin fecha |
| Garajes | No; una máquina recogida es un ítem | Sin fecha |
| Remolques | Hecho: enganche, hasta seis en fila | Entrega 3 |
| Automatización sin operador | Solo las plantas de procesamiento, aparcadas | Las demás, al final: es lo que más puede cargar el servidor |

## Lo que decide Sack

1. El orden de las entregas.
2. Si los túneles grandes (plan `2026-12-26-vehiculos-v2-tuneles.md`) van antes o después de la entrega 2.
