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

## Propuesta — Carreteras y coches · sin fecha

Idea de Sack (2026-12-27): si se asfalta, hacen falta el asfalto, las carreteras y, por tanto, coches. La pavimentadora ya pone cualquier bloque macizo.

- **Asfalto:** un bloque propio, su receta y su planta o su mezcla; una regla de asfaltar y otra que pinte las líneas.
- **Carreteras:** que rodar por ellas se note, en velocidad y en consumo.
- **Coches:** utilitario, camioneta, deportivo, furgoneta. Se conducen como las máquinas de ruedas, pero necesitan más de un asiento.

Antes hay que decidir: si el asfalto es un bloque del juego (gratis para el servidor) o uno de Utilities (con textura propia, pero más caro por
kilómetro), si los coches van en este módulo o en otro a la venta, y si esto va antes o después del procesamiento.

## Propuesta — Los trabajadores usan las máquinas · sin fecha

Idea de Sack (2026-12-27): que los trabajadores de RPGRoll-Workers puedan usar esta maquinaria.

- **Qué harían:** el minero, con una perforadora o una excavadora; el leñador, con la taladora; y cualquiera podría atender una planta: llevarle material,
  vaciarla y encenderla.
- **Lo que hay:** Workers ya tiene un comportamiento por oficio, su zona de trabajo, almacenes y sueldos,
  y otro módulo puede registrar los suyos con `WorkersAPI.registerBehavior`. Las plantas ya trabajan sin piloto. Las demás
  máquinas solo obedecen a un jugador: sus teclas, su mirada y sus permisos.
- **Lo que falta:** que una máquina acepte a un piloto que no sea un jugador, y órdenes sencillas para él: ir a un sitio, trabajar una zona, descargar y volver.

Antes hay que decidir: por qué oficio se empieza, con qué permisos trabaja (los del dueño del trabajador, conectado o no), qué pasa si el dueño se
desconecta, cuántas máquinas a la vez y quién paga la energía. Es la automatización más cara para el servidor, así que se mide antes de ampliarla.
Atender plantas es el primer paso más barato: no hay que conducir nada.

## Sistemas

| Sistema | Hoy | Cuándo |
|---|---|---|
| Piezas intercambiables: taladros, brazos, ruedas, orugas, cucharones, accesorios | Hecho, 15 ranuras y 160 módulos | Entrega 1 |
| Mejoras internas: motor, batería, almacén, refrigeración | Hecho | Entrega 1 |
| Energía y combustible | RE, placa solar, diésel con carbón, biomasa y combustibles líquidos | Hecho |
| Operador | Hecho: un jugador | Copiloto, si se pide |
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
