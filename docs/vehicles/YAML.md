# Editar y crear máquinas y módulos

Todo está en `plugins/RPGRoll-Vehicles/`: una máquina por archivo en `vehicles/` y un módulo por archivo en `modules/`. El nombre del archivo
es su id (`a-z`, `0-9` y `_`).

- **Cambiar algo:** edita el archivo y usa `/rpgvehicles reload`. Baja a quien esté conduciendo; las máquinas puestas siguen en su sitio con
  sus módulos, su energía y su bodega.
- **Quitar algo:** `enabled: false`. No borres el archivo: los que trae el plugin se vuelven a crear al arrancar.
- **Si un archivo está mal,** se omite solo ese, y la recarga y la consola dicen cuál y por qué.
- **El id no puede repetirse** con el de otro módulo, máquina ni ítem de Utilities y sus expansiones.
- **Para que se pueda fabricar,** añade su receta en `recipes.yml`. Sin receta se da con `/rpgu give <jugador> <id>`.

## Un módulo nuevo

```yaml
# modules/mi_motor.yml
slot: engine            # la ranura donde va
size: small             # small, medium o large: cabe en ranuras de su tamaño o mayores
tier: 2                 # 1 a 5
name: {es: Motor de carreras, en: Racing engine}   # o un solo texto para todos los idiomas
lore: Corre mucho y gasta más
item: "rpgroll_vehicles:engine_turbo"              # modelo del ítem; sin esto, rpgroll_vehicles:<id>
stats: {speed: 1.5, drive-energy: 2}
parts:                                             # lo que se ve en la máquina; puede faltar
  - {model: "rpgroll_vehicles:engine_turbo", at: [0, 0, 0]}
```

Ranuras: `front`, `rear`, `tool` (cabezal del brazo), `engine`, `battery`, `motion`, `boost`, `cooling`, `storage`, `lights_front`,
`lights_rear`, `top`, `side`, `chassis`, `accessory`.

### stats

| Se suman | Qué es |
|---|---|
| `hardness`, `rate` | Dureza máxima y bloques por segundo. Solo en la herramienta |
| `reach`, `step` | Bloques de más de alcance y de escalón |
| `slots`, `battery`, `tank` | Pilas de bodega, RE y mB de depósito de más (1000 mB son un cubo) |
| `cooling` | Calor que quita por segundo |
| `solar`, `burn`, `smelt` | RE por tick al sol; RE por pieza que quema; RE que cuesta fundir una pieza (las piezas, en `items`) |
| `light`, `beam`, `drain` | Fuerza de la luz (0 a 15), hasta dónde llega y RE por tick en uso |
| `scan`, `scan-energy`, `scan-detail` | Radio (hasta 32), RE por pulso y detalle: 1 dirección, 2 qué mineral y altura, 3 distancia |
| `feed`, `outlet`, `suction` | En una planta: piezas por segundo que coge del cofre de delante, piezas por segundo que saca por detrás y cubos por segundo que coge del agua o la lava de delante |
| `torches`, `ram`, `fortune` | Bloques entre antorchas, daño al embestir y nivel de fortuna |

| Se multiplican (1 = igual) | |
|---|---|
| `speed`, `acceleration`, `turn`, `drive-energy` | Conducir |
| `work-speed` | Velocidad con la herramienta encendida, o tirando de otro vehículo |
| `dig-rate`, `dig-energy`, `heat` | Rapidez, gasto y calor al trabajar |
| `offroad` | Velocidad fuera de la carretera. Solo cuenta en los coches |

`turns: {OAK_LOG: OAK_PLANKS 4}` convierte lo que entra en la bodega: cada tronco, en cuatro tablones (de 1 a 16).

`fuels: {fuel: 60, lava: 20}` quema líquidos del depósito: las RE que da cada mB. Los nombres son los de `fluids.yml` de Utilities.

`armor` es la parte del daño que para (0.3 = 30 %, tope 80 % entre todos). `in-place`, `silk`, `trash` y `beep` se activan con 1. Los números de
un módulo de `boost` solo cuentan mientras se mantiene Ctrl. `effects: {night_vision: 1}` da pociones al piloto.

### work: lo que hace una herramienta

| `type` | Ranura | Qué hace | Opciones |
|---|---|---|---|
| `dig` | `front`, `rear` | Quita lo que tiene delante | `width`, `height`, `from` (desde qué altura; negativo = bajo el suelo), `only`, `fill`, `level`, `fell`, `replant` |
| `arm` | `front`, `rear` | Un brazo; necesita un cabezal. Cómo se maneja lo elige cada piloto en el panel | `boom`, `stick` (largos en bloques), `shape`: `jointed` (la normal), `cable`, `telescopic`, `mast`, `crane`, `jib` o `gantry` |
| `head` | `tool` | El cabezal de un brazo | `width`, `height`, `only`, `fell`, `replant`, `lift`, `load`, `hoist`, `pour` |
| `convert` | `front`, `rear` | Cambia el suelo que pisa | `width`, `convert: {DIRT: DIRT_PATH}` |
| `dump` | `front`, `rear` | Suelta la bodega, `rate` pilas por segundo, en la máquina, el cofre o el suelo que tenga a ese lado | `only`: lo único que suelta |
| `place` | `front`, `rear` | Pone bloques de la bodega, `rate` por segundo | `width`, `height` (hasta 32), `from` (hasta -32), `only`, `devices`, `swap`, `once` |
| `mix` | `front`, `rear` | Amasa bloques con lo de la bodega y el líquido del depósito; `rate` bloques por segundo y `drain` RE por tick | `convert`, `with`, `fluid`, `water`, `amount` |
| `line` | `rear` | Pinta rayas en la carretera al avanzar, con tinte de la bodega; `rate` son los bloques de raya por tinte y `drain`, las RE de cada medio bloque | |
| `process` | `front` | Hace las recetas de las máquinas fijas de Utilities con lo que hay en la bodega | `recipes`: los ids de esas máquinas; `batch`: cuántas a la vez (1 a 64) |
| `sort` | `front` | Lleva cada cosa de la bodega al cofre cercano que ya tenga de lo mismo; `rate` piezas por segundo y `drain` RE por tick | `reach`: a cuántos bloques busca (1 a 16) |
| `pump` | `front`, `rear` | Llena o vacía el depósito, `rate` cubos por segundo. El sentido se elige en el panel | |
| `hitch` | `front`, `rear` | Engancha y suelta otro vehículo | |
| `winch` | `front`, `rear` | Echa un cable a otro vehículo, o a un bloque para tirar de sí mismo; `rate` bloques por segundo y `drain` RE por tick | `boom`: el largo del cable |
| `platform` | `front` | Sube y baja al piloto, que arriba pica y coloca con las manos; `drain` RE por tick al subir | `boom`: lo que sube |

`only` es la lista de lo que toca: nombres de bloque, etiquetas del juego con `#`, como `"#minecraft:logs"`, o finales de nombre con `*`, como `"*_CONCRETE"`. Sin ella, todo lo que pueda romper. `fill: true`
tapa además los huecos del suelo con lo de `only` que lleve en la bodega. `fell: true` se lleva entero el árbol que toque, y `replant: true` planta otro
en su sitio si lleva el brote. Con `fell`, pon `"#logs"` y `"#leaves"` en `only`.
`level: true`, con `fill`, fija la altura al encenderla: corta y rellena a esa cota aunque la máquina suba o baje, hasta ocho bloques de hondo.
`lift: true` son horquillas: levantan un cofre, barril, tolva o caja de shulker con lo de dentro. Con `telescopic`, `boom` es lo que mide recogido y
`stick` lo que sale; con `mast`, `stick` es lo que sube y `boom` lo que sale hacia delante.

Un **gancho** es `lift: true` con `load`: además de cofres, coge bloques sueltos en cubos de hasta ese lado (1 a 3) y hasta la dureza de `hardness`.
Coge solo los que son como el que se mira, así que no se lleva el suelo de debajo; mirando un cofre, solo cofres. Cada bloque ocupa una pila de la
bodega mientras cuelga: un cubo de lado 3 necesita 27 libres. `hoist: true` coge también una máquina entera, de nivel igual o menor.

En las grúas el cable cuelga recto y `stick` es lo largo que es. Con `crane`, la pluma, de `boom` bloques, sube y baja; con `jib` no se inclina y un carro
la recorre; las dos necesitan `turret: true`. Con `gantry`, un puente va y viene, y `boom` es lo que alcanza a cada lado.

**Colocar** (`place`): al encenderla elige el primer bloque de la bodega que sirva y no cambia hasta que se apague o se acabe. Sin `only` ni
`devices` vale cualquier bloque macizo que no caiga, no ocupe dos huecos ni guarde nada dentro. Detrás, trabaja justo después de la máquina; delante,
antes de pisar. `from: -1` es el suelo.

- `swap: true` pica lo que haya en el sitio, hasta la dureza de `hardness`, y lo mete en la bodega. Sin él, solo ocupa huecos y líquidos.
- `once: true` pone una columna de `width` × `width` y `height` de hondo, de arriba abajo, y se apaga. Mientras tanto la máquina no se mueve.
- `devices: ["pipe_*", energy_cable_t3]` son los bloques de Utilities que también tiende, por id; con `*` al final, todos los que empiecen así.

**Verter** (`pour: true` en un cabezal): llena desde el fondo el hueco al que apunta el piloto, hasta la altura a la que apuntaba al pulsar. `width` es
lo que se extiende y `height`, lo más hondo que llega.

**Amasar** (`mix`): cada mezcla gasta un ítem de los de `convert`, lo de `with` y `water` mB de agua, y da `amount` bloques. Si falta agua en el depósito,
usa los cubos de la bodega. El depósito lo pone la `stats: {tank: …}` de cualquier módulo.

```yaml
work: {type: mix, with: {SAND: 4, GRAVEL: 4}, water: 1000, amount: 8, convert: {RED_DYE: RED_CONCRETE}}
```

Con `fluid` gasta otro líquido en vez de agua, por ejemplo `fluid: crude_oil`; entonces `water` son los mB de ese. Los cubos de la bodega solo valen para el agua.

**Procesar** (`process`): las recetas son las de RPGRoll-Utilities-Machines; sin esa expansión la máquina lo dice y no trabaja. El tiempo, la energía y los
líquidos salen de cada receta: `dig-rate` acorta el tiempo y `dig-energy` cambia el gasto. Si cambias una receta allí, cambia también aquí.

```yaml
work: {type: process, recipes: [crusher, pulverizer], batch: 4}
stats: {dig-rate: 1.5, tank: 32000}
```

- La bodega se parte en dos: la mitad izquierda es de entrada y solo admite lo que la máquina usa; la derecha es para lo hecho.
- `tank` es la capacidad de cada uno de sus dos depósitos, el de entrada y el de lo hecho. Las recetas con dos líquidos distintos de entrada, o dos de
  salida, no se hacen.
- Una planta y una clasificadora siguen trabajando sin nadie dentro mientras su chunk esté cargado. Tras reiniciar el servidor quedan apagadas.
- Las cintas (`feed` y `outlet`) usan los cofres y máquinas que pueda abrir quien la encendió. Con él desconectado, solo los que ya usaba.

## Carreteras

En `config.yml`, `roads`:

- `floors` — qué bloques son carretera y cuánto agarran. El asfalto es `PETRIFIED_OAK_SLAB`: una losa que no sale en supervivencia y que el paquete de
  recursos dibuja como asfalto. Una losa sola sirve de rampa entre dos alturas.
- `speed` y `energy` — cuánto más corren y cuánto gastan sobre carretera las demás máquinas de ruedas. Las de orugas van igual.
- `marks-per-chunk` — cuánta pintura cabe en cada chunk. Una raya recta es una pieza por cada 16 bloques.

El asfalto sale de la mesa del juego (grava, arena y carbón) o, en más cantidad, de la mezcladora con el tambor de asfalto y crudo. `asphalt.craft` es
cuánto da la mesa. La pavimentadora lo pone entero y gasta dos losas por bloque; en un escalón de medio bloque deja la rampa.

Lo pintado, con la pintalíneas o con el rodillo de mano, se va al romper su suelo. No se vuelve ítem: el tinte se gasta.

## Los maquinistas de RPGRoll-Workers

Con RPGRoll-Workers puesto, este plugin copia el oficio a `plugins/RPGRoll-Workers/professions/machinist.yml` si no está. Edítalo allí: sueldo,
aspecto, horario y reglas, como cualquier otro oficio. No le cambies el `id`. Para quitarlo, no contrates ninguno: si borras el archivo, vuelve al arrancar.

- **Ponerlo:** `/workersadmin spawn machinist` (administrador) y `/workers hire` mirándolo. Su hogar es donde aparece.
- **Qué atiende:** las plantas de quien lo contrató, y las de quien confíe en él en Utilities, que estén aparcadas, a menos de `workers.reach`
  bloques de su hogar y con algún cofre elegido. Las demás máquinas necesitan un jugador.
- **Los cofres:** botón del casco en la bodega de la planta. Clic, de cuál toma; clic derecho, en cuál deja; con Mayús, ninguno. Se preguntan a las
  protecciones al elegirlos y otra vez cuando su dueño está conectado. Recoger la máquina los olvida.
- **Encender:** si la planta tiene material y energía, la enciende aunque la hayas apagado tú. Para dejarla parada, quítale los cofres.
- **Sin nadie cerca** también trabaja, con su chunk cargado. A más de 32 bloques de un jugador el servidor congela a los aldeanos, así que el viaje cuenta
  su tiempo (unos 16 segundos) sin caminar y él espera en su hogar.
- **La energía** la paga la máquina, como siempre. Él no la recarga.
- **config.yml:** `workers.reach` (24 bloques) y `workers.load` (64 cosas por viaje).

## Los perforistas

Otro oficio, `professions/driller.yml`: conduce una perforadora y cava la zona que elijas. Se copia, se contrata y se quita como el maquinista
(`/workersadmin spawn driller`).

- **Qué máquina:** una con un taladro que abra un túnel en el que ella quepa; hoy, la Perforadora ligera con cualquiera de sus taladros. Una máquina
  nueva tuya vale si su `tunnel` es al menos tan ancho y alto como su `size` y su herramienta es `work: {type: dig}` sin `only`, `level`, `width` ni
  `height`.
- **La zona:** apárcala mirando a donde quieras cavar y pulsa el botón del pico en su panel. Se elige el largo, cuántas galerías, el cofre de descarga y
  se ve la zona en el mundo antes de empezar. Las galerías salen en abanico desde donde está aparcada y luego van paralelas, a su misma altura.
- **Cómo trabaja:** cava una galería, vuelve marcha atrás por ella, descarga en el cofre y va a por la siguiente. También vuelve con la bodega llena, con
  poca energía, de noche, con hambre, al pararlo o si te desconectas. Junto a un muelle de vehículos se recarga y descarga sola.
- **Solo contigo conectado,** y con su chunk cargado: las protecciones preguntan por un jugador. Cava en tu nombre y donde tú no podrías romper, no rompe.
- **Deja la galería** si encuentra lava, una zona protegida, un hueco de más de un bloque de hondo, algo que no puede romper (cofres, máquinas, obsidiana
  con un taladro ligero) o si se aleja más de tres bloques de su altura.
- **Mientras la lleva él** nadie más se sube ni la recoge. Páralo en el panel; para despedirlo, espera a que se baje.
- **Tras un corte** sigue por donde iba. Si alguien mueve la máquina, el encargo se anula. Recogerla lo borra.
- **config.yml:** `workers.reach` (de su hogar a donde está aparcada) y `workers.mine: {length: 48, lanes: 9}`, lo más grande que puede ser la zona.

## Los taladores

Otro oficio, `professions/feller.yml`: conduce la Taladora industrial por la zona que elijas (`/workersadmin spawn feller`). Lo dicho de los perforistas
sobre contratarlo, pararlo, despedirlo, el cofre, la energía, los cortes y estar conectado vale igual para él.

- **Qué máquina:** una que lleve delante un módulo con `work: {type: dig, fell: true}`. Las que talan con un brazo necesitan un jugador.
- **La zona:** botón del hacha en su panel. Se elige el largo y el ancho, hacia donde mira la máquina, y se ve en el mundo antes de empezar.
- **Cómo trabaja:** mira qué árboles hay, va al más cercano al que pueda llegar, lo tala entero, planta su brote si lleva alguno y va a por otro. Vuelve a
  descargar cuando le quedan menos de 8 ranuras libres. Se guarda una pila de cada brote para replantar.
- **No termina nunca:** cuando no queda ninguno espera en casa y vuelve a mirar cada minuto, hasta que lo pares.
- **Por dónde va:** rodea muros, agua, pozos y vallas, sube y baja escalones de un bloque, y puede salirse hasta 6 bloques de la zona para rodear algo.
  Los árboles que le cierran el paso los tala.
- **Qué no toca:** los troncos sin hojas propias (casas, cercas, pilas), las hojas puestas a mano y los árboles de fuera de la zona. Un árbol con el que no
  pudo, por protegido o porque no llega, lo deja 10 minutos.
- **Bajo techo no los ve:** un árbol dentro de una cueva o de una nave no cuenta.
- **Junto a una casa:** cuenta como árbol lo que llega al suelo y acaba en su propia copa; una pared o un poste, aunque los toquen las hojas, no. Si un árbol
  tiene sus troncos pegados a los de una casa, lo deja en pie. Si el servidor se apaga a medio árbol, puede quedar el tronco pelado.
- **config.yml:** la misma `workers.mine`; de ancho, 8 bloques por cada `lanes`.

## Los excavadores

Otro oficio, `professions/digger.yml`: abre un hoyo a cielo abierto con una excavadora (`/workersadmin spawn digger`). Lo dicho de los perforistas sobre
contratarlo, pararlo, despedirlo, el cofre, la energía, los cortes y estar conectado vale igual para él.

- **Qué máquina:** una con cabina giratoria (`turret: true`), un brazo articulado delante y un cabezal que cave de todo: los cucharones (menos el ancho,
  que solo coge tierra), el martillo o las mandíbulas. Con una garra, un gancho o una manguera no vale. Sirven la mini, la hidráulica, la de ruedas y la
  de orugas. La dragalina, que va por cable, y la retroexcavadora necesitan un jugador.
- **El hoyo:** botón de la pala en su panel. Se elige el largo, el ancho y la hondura, y se ve en el mundo antes de empezar. Empieza delante de la máquina,
  sin quitarle el suelo. Cuanto más largo, más hondo puede ser: hace falta sitio para la rampa.
- **Cómo trabaja:** capa a capa, de arriba abajo; se pone donde más alcance, cava alrededor y se mueve. Deja una rampa en el centro, de un escalón cada dos
  bloques (tres si la máquina es grande), por la que baja y sale. También quita lo que sobresale del suelo dentro de la zona, hasta 24 bloques de alto si llega con el brazo.
- **Qué deja:** lo que toque agua o lava, para que no entren; lo protegido; lo que su cabezal no puede quitar, y lo que no alcanza sin quedarse encerrada.
  Deja también lo que haya debajo, avisa una vez por motivo y sigue con lo demás.
- **Hoyos hondos:** con 9 de ancho, desde la capa 7 el brazo de serie no llega al pie de la rampa y deja ahí un poco. Con 17 de ancho llega a todo.
- **Al acabar** vuelve a su sitio, descarga y se baja. Si cambias la medida, el hoyo se repasa desde arriba.
- **config.yml:** la misma `workers.mine`; de ancho, 8 bloques por cada `lanes`, y uno más.

## Una máquina nueva

Copia la que más se parezca. Las medidas van en bloques, la velocidad en bloques por segundo y el giro en grados por segundo.

- `drive: {forward, reverse, acceleration, turn, energy}` — `energy` son RE por tick al andar.
- `size: {width, height, length, seat, seat-z}` — lo que choca, la altura del asiento y cuánto queda por delante del centro.
- `tunnel: {width, height, start, reach}` — lo que abre por defecto y desde dónde. Puede faltar.
- `battery`, `storage` (pilas), `cooling` (calor que quita sin módulos; 100 de calor la para).
- `turret: true` — la cabina gira con el brazo, menos el tren de rodaje y las piezas con `fixed: true`.
- `arm: bite` — cómo se maneja su brazo hasta que el piloto elija otra forma: `bite`, `hold`, `levers` o `haul`.
- `rails: true` — solo anda por las vías del juego.
- `size.seat-x` — cuánto queda el asiento de quien conduce a la izquierda del centro (negativo = a la derecha).
- `seats: [[x, y, z], …]` — los asientos de los acompañantes, hasta siete. Quién puede subir se elige en el panel.
- `drive.offroad` — la velocidad fuera de la carretera; con él, la máquina es un coche: `forward` es la de carretera, con un tope de 20, y admite los
  módulos con `kind: road`. Sin él va igual por todas partes.
- `paint: "#rrggbb"` — el color de fábrica. Con él, un clic con un tinte en la mano la pinta. El modelo tiene que llevar piezas que se tiñan.
- `horn` — el tono de la bocina (1 = normal, más bajo = más grave). La toca quien conduce con Q y aparta a los animales.
- `fixed: true` — no anda: es un puesto de mando. Con `size.legs`, además, es un pórtico: solo choca con sus cuatro patas, de ese grueso, y con el puente.
- `slots` — cada ranura con `size`, `at: [x, y, z]`, `scale`, `yaw`, y `accepts` si solo admite ciertos `kind`. En `motion`, `axles` son los ejes.
  Una ranura que no pongas no existe en esa máquina. `motion` es obligatoria.
- `default-modules` — con lo que sale de fábrica. Obligatorio para `motion` y para cada herramienta.
- `body` — las piezas de la carrocería.

`spin` mueve una pieza: `wheel`, `drill`, `track`, `chain`, `fan`, `radar`, `boom`, `stick`, `bucket`, `trolley` (el carro de una grúa), `light`, `brake`,
`cable` (el del cabrestante; `radius` es la mitad de su largo), `rise` (sube con la plataforma), `scissor` (se estira con ella), `tip` (se levanta al
volcar) y `load` (crece con lo que lleva la bodega; `radius` es la mitad de su alto). `track`, `chain`, `light` y
`brake` usan también el modelo `<modelo>_on`, y `brake` el `<modelo>_brake`.

Un modelo propio va en el paquete de recursos del servidor; aquí se pone su nombre, como `"mipaquete:mi_pieza"`.
