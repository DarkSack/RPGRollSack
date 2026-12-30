# RPGRoll Utilities — Historial de cambios

Formato: una sección por versión publicada de cada plugin. Cada versión incluye una nota de
actualización (qué migra, qué hay que tocar en la configuración, si hace falta copia antes de actualizar).

## RPGRoll-Utilities-Machines 1.0.1 (2026-12-30)

- El fondo del menú de las 28 máquinas marca las casillas de los dos botones de pedidos que añadió la base 1.3.0. Con la 1.0.0 esos botones salen sin
  marco; todo lo demás funciona igual.

Actualización: cambiar el jar, reiniciar y publicar el paquete con `/srp publish`. No migra nada.

## RPGRoll-Utilities 1.3.0 (2026-12-30)

- Lo que hace falta para los pedidos de RPGRoll-Utilities-Storage: con ella, el menú de cada máquina de recetas tiene dos botones más, si da turno a los
  pedidos y para quién trabaja ahora. Sin Storage no salen y nada cambia.
- Sección nueva `orders` en `config.yml`; se añade sola.
- `/rpgu admin orders` lista y cancela los pedidos del servidor.

Actualización: cambiar el jar y reiniciar. No migra nada de la base. Machines y Transport valen los que haya.

## RPGRoll-Utilities 1.2.1 (2026-12-29)

- La leche es un fluido, con su cubo. Se añade sola al `fluids.yml` que ya exista.
- API: `UtilitiesApi.push` de una máquina de trabajo saca solo lo terminado, por sus caras de salida. De los demás dispositivos, todo, como antes.
- La necesita RPGRoll-Cooking-Industrial.

## RPGRoll-Utilities-Storage 1.0.0 (2026-12-30)

### Almacenes (fase 6A)

- Expansión nueva, RPGRoll-Utilities-Storage. Pide RPGRoll-Lib 1.1.20, la base 1.3.0 y Transport 1.0.0.
- Cajón, cajón de cuatro, cajón compactador y barril: de 1 024 a 65 536 de un mismo objeto. Se ven, se llenan y se vacían por el frente.
- Controlador de cajones: una pared entera se ve, se busca y se llena desde un sitio.
- Cofres de 90, 135, 180 y 270 huecos, con páginas, buscador, orden y guardado rápido. Uno mejor se pone encima del que hay, agachándose, y conserva lo
  de dentro.
- Tanque de experiencia y papeleras de objetos, de líquidos y de energía. Las papeleras solo borran lo que se les marca, y después que nadie.
- Las tuberías, el extractor y el indexador trabajan con todas las piezas sin insertador. Un cajón vacío no se estrena por tubería.
- Límite propio en `config.yml`: `limits.storage-per-player` (500) y `limits.storage-per-chunk` (128).

### Discos y terminal (fase 6B)

- Unidad de discos: ocho discos en un bloque, unida a la red por tubería sin insertador. Gasta 8 RE por tick y 2 más por disco.
- Ocho discos, de 1K a 16M: hasta 63 objetos distintos cada uno, con todos sus datos (encantamientos, nombres, libros). Lo de dentro vive en la base, y
  el ítem solo lleva un número y una llave: de dos copias vale una.
- Un disco con algo dentro no se quema, no explota ni desaparece en el suelo. Si cae al vacío se puede rescatar durante 30 días
  (`disks.keep-lost-days`) con `/rpgu admin disk list` y `restore`.
- Terminal de almacén: lo mismo que el indexador, y además guarda; con un clic, el inventario entero menos la barra.
- Lista de personas en la terminal: mirar, guardar y sacar, cada cosa por separado.
- Terminal inalámbrica y transmisor de alcance: la red en la mano, a 64 bloques de la terminal o de un transmisor.
- Monitor: enseña cuánto hay de un objeto en la red y da señal por encima o por debajo de una cantidad.

### Pedidos (fase 6C)

- Procesador de fabricación: desde la terminal se pide un objeto y la red lo hace sola, con las recetas de la mesa de crafteo, las de las mesas de Utilities
  (con una mesa dentro) y las de las máquinas. No hacen falta plantillas.
- Antes de empezar enseña el plan: qué gasta, qué fabrica, qué sobra, cuánto tarda y la energía. Se puede elegir otra manera de hacer algo y apartar
  lo que no se quiera gastar.
- Cada procesador lleva un pedido; con varios, varios a la vez. Un paso se reparte entre todas las máquinas que valgan, hasta 64.
- Las máquinas de la red dan turno: acaban lo suyo, trabajan para el pedido y vuelven a lo suyo. Su dueño elige en su menú entre dar turno, solo si está libre
  y nunca, y puede soltarla en cualquier momento.
- Cancelar devuelve al almacén lo no gastado y lo ya hecho. Si se rompe una máquina con piezas dentro, se vuelve a pedir solo esa parte.
- Permiso nuevo en la lista de personas de la terminal: pedir.
- `/rpgu admin orders` lista los pedidos de todo el servidor y cancela uno. Empezar, acabar y cancelar quedan en la auditoría.

## 2026-12-29 — RPGRoll-Utilities 1.2.0 y RPGRoll-Lib 1.1.21

En la tienda junto a RPGRoll-Vehicles 1.0.0, que la pide. Trae ya en la base lo que usará RPGRoll-Utilities-Storage, que sigue sin publicar.

### Cambios en la base


- Un clic en el indexador justo cuando el chunk de lo pedido se descarga ya no dice «todavía se está cargando»: se repite solo.
- Al guardar un inventario se escriben solo los huecos que cambiaron.
- La base vuelve a cargar con una RPGRoll-Lib anterior a la 1.1.19.
- Los menús de los plugins pueden atender el arrastre de objetos (Lib 1.1.20, `InventoryGUI.handleDrag`).

### API para expansiones con datos propios

- `UtilitiesApi.storage()`: transacciones en la base de Utilities y un acompañante (`Companion`) que se guarda en la misma transacción que los
  dispositivos.
- `registerItem`: ítems de una expansión como resultado de recetas, en `/rpgu give` y en `/dar`. `trusts`: la confianza de `/rpgu trust`.
  `push`: pasa el inventario de un dispositivo a las máquinas y tuberías pegadas.
- `machineRecipes`, `recipeItems`, `chests`, `fluidOf`, `fluidIn` y `fluidName`: las recetas de las máquinas, los cofres sin duplicar y los fluidos.
- La usa RPGRoll-Vehicles. Nada de lo que ya había cambia.

Actualización: cambiar los jars de la Lib y la base y reiniciar. Crea solas las tablas `u_device_bin`, `u_disk` y `u_disk_item`; lo que ya había no cambia. Hacer copia antes. No hace
falta tocar Transport ni Machines.

## 2026-12-27 — RPGRoll-Utilities 1.1.1

- Buscar en el indexador ya no cierra el menú ni pasa por el chat: sale la caja de texto del juego encima y, al pulsar Buscar, el menú está ahí con
  los resultados. Trae escrita la búsqueda anterior; Volver y Escape la dejan como estaba.
- Arreglado: al actualizar desde la 1.0.0, `config.yml` no recibía la sección `indexer` (`max-chests` y `download-names`).

Actualización: cambiar el jar de la base y reiniciar. No migra nada y no hace falta tocar Transport ni Machines.

## 2026-12-27 — RPGRoll-Utilities 1.1.0 y RPGRoll-Utilities-Transport 1.0.0

Primera versión de Transport en la tienda, en acceso anticipado. Pide RPGRoll-Utilities 1.1.0. RPGRoll-Utilities-Machines sigue en la 1.0.0.

### Fase 5A: tuberías de objetos

- Expansión nueva, RPGRoll-Utilities-Transport, que pide la base 1.1.0. Trae la tubería, el extractor, el insertador, el nodo de transferencia,
  el interruptor, la tarjeta de filtro avanzado y el medidor de flujo.
- Las tuberías unen máquinas por las mismas caras de entrada y salida de siempre, y llevan los objetos al instante.
- El extractor y el insertador trabajan con cofres normales, trampa y de cobre y con barriles, también dobles. Una caída del servidor no pierde ni
  duplica lo que pasó por la tubería.
- El dueño de la pieza tiene que poder romper el cofre: en el terreno de otra persona no saca nada sin su permiso. Un cofre con llave, o de botín
  sin abrir, no se toca.
- Cada extremo tiene filtro (9 marcas; con la tarjeta, 27, cada una con cantidad y con lo que se mira de ella), prioridad, reparto por turnos o
  equilibrado, señal de redstone y frente. Su menú dice por qué está parado y cuánto movió en el último minuto.
- `/rpgu admin network inspect` cuenta también la red de tuberías de la pieza que se mira.
- `config.yml` gana `limits.transport-per-player` (300), `limits.transport-per-chunk` (64) y `effects.pipes`; en uno ya instalado se añaden solos.
- Permiso nuevo: `rpgutilities.transport.use` (de serie, para todos), para usar el medidor.
- Para los archivos de `blocks/`: `type: pipe`, `extractor`, `inserter`, `transfer_node` y `switch`, y `rate`.
- Nota de actualización: nada colocado cambia. Se crean dos tablas, `u_chest` y `u_chest_move`, con copia automática antes. Volver a la 1.0.0
  con tuberías puestas no está soportado.

### Fase 5B: conductos de fluidos y experiencia

- Transport gana el conducto de fluidos, el de experiencia, el universal (los dos, la tubería y un cable T3 en una sola pieza) y la válvula.
- Los conductos unen máquinas, generadores, bombas y tanques por sus caras de entrada y salida. Caben varios líquidos en la misma red y cada
  destino coge el que usa: primero los que lo gastan, por turnos, y después los tanques. Pasa lo mismo que entre dos pegados.
- La válvula separa dos redes: abierta o cerrada, con señal de redstone, un solo líquido y de 100 a 4 000 mB por segundo.
- En el menú de un tanque se elige qué líquido admite.
- En el menú de una máquina, un tanque o un generador, Mayús y clic derecho dos veces con el cursor vacío tira lo que tiene un depósito. No se
  recupera, y queda en la auditoría. La experiencia no se tira: se saca.
- El medidor de flujo y `/rpgu admin network inspect` cuentan también las redes de líquidos y de experiencia.
- Por un conducto o una tubería, una máquina solo recibe lo que puede combinar con lo que ya tiene: así no se atasca.
- Para los archivos de `blocks/`: `type: conduit`, con `carries: [item, fluid, experience, energy]`, y `type: valve`.
- Nota de actualización: nada colocado cambia y la base no se migra.

### Fase 5C: enlaces y señales

- Transport gana el puente de red, el transmisor y el receptor inalámbricos, el conector dimensional y el cable de señales.
- Un enlace o un puente pasa objetos, líquidos, experiencia y energía en un sentido, cada cosa con su botón, con nueve marcas y con redstone. No
  guarda objetos ni líquidos; de energía, lo que pasa en un segundo.
- El inalámbrico llega a 512 bloques en su mundo; el dimensional, a cualquier distancia entre el mundo principal, su Nether y su End. Las
  dos cosas se cambian en `config.yml`: `links.wireless-range` y `links.dimensional-worlds`.
- Cada transmisor envía hasta a ocho receptores de su dueño, que se eligen en una lista. Solo el dueño y los administradores ven las coordenadas.
- Si el otro extremo no está cargado, el enlace se para y sigue solo cuando vuelve. El menú y el medidor dicen el motivo.
- El cable de señales lleva la redstone a las máquinas, extremos, válvulas, interruptores y enlaces que toca, sin límite de distancia.
- Arreglado: la energía que se mueve en un ciclo se guarda toda junta. Antes, una caída justo después de descargarse un chunk podía duplicar la
  que acababa de pasar de una pieza a otra.
- Arreglado: los turnos de una red ya no vuelven a empezar cuando otra cambia o se carga un chunk; el primer destino se quedaba con más.
- Para los archivos de `blocks/`: `type: link` (con `role` y `reach`), `type: bridge` y `type: signal`.
- Nota de actualización: nada colocado cambia y la base no se migra.

### Fase 5D: indexador

- Transport gana el indexador (T4). Unido por tuberías, enseña en un solo menú lo que hay en todos los cofres de su red, lo busca y lo saca al
  instante. Ve hasta 512 cofres; se cambia en `config.yml` con `indexer.max-chests`.
- Se busca por el nombre en el idioma del jugador (español, inglés o portugués), por el nombre puesto en un yunque y por el id. Clic: una
  pila. Clic derecho: uno. Mayús y clic: todo lo que quepa.
- Recuerda los cofres que no están cargados y también saca de ellos, sin ir. El menú dice cuánto hay lejos y cuánto hace que se vio.
- Solo salen los cofres que ese jugador puede usar. Los lejanos y las coordenadas, solo para el dueño del indexador.
- Las tuberías trabajan también con las shulkers y con contenedores de otros plugins: los almacenes de RPGRoll-Furniture 1.1.15 ya
  funcionan, y cualquier plugin puede sumarse con la interfaz de RPGRoll-Lib 1.1.19 (ver `ARCHITECTURE.md`).
- La tubería enseña un brazo hacia los cofres con los que trabaja.
- Para buscar en español y portugués se bajan una vez de Mojang los nombres del juego. Se apaga con `indexer.download-names: false`; entonces se
  busca en inglés. No se envía nada.
- El medidor de flujo y `/rpgu admin network inspect` cuentan los indexadores y sus cofres.
- Para los archivos de `blocks/`: `type: indexer`.
- Nota de actualización: nada colocado cambia. Se crean dos tablas, `u_index_chest` y `u_index_link`, con copia automática antes. Sigue valiendo
  RPGRoll-Lib 1.1.16; los contenedores de otros plugins piden la 1.1.19.

## 1.0.0 (2026-12-25) — RPGRoll-Utilities y RPGRoll-Utilities-Machines

Primera versión en la tienda, en acceso anticipado. Reúne todas las fases de abajo.

### Actualizar sin perder los cambios

- Al poner un jar nuevo y reiniciar, los archivos de datos reciben solos lo de esa versión: materiales, recetas, fluidos, energía y todos
  los de `blocks/`. Lo que hayas cambiado o borrado se queda como lo dejaste, y tus comentarios también.
- Si una entrada que cambiaste también cambió de serie, se queda la tuya y el log enseña la nueva.
- Antes de cambiar un archivo se guarda el tuyo en `backups/archivos-<fecha>/`. Uno con un error de YAML no se toca, y el log lo dice.
- Una carpeta nueva, `.stock/`, guarda lo que se entregó. No la edites: sirve para saber qué cambiaste tú.
- Nota de actualización: la primera vez no se sabe qué cambiaste, así que solo se añade lo que falte; puede volver algo que borraste.

### Fase 4E: cuatro máquinas de varios bloques

- Cuatro máquinas nuevas en Machines que se montan con carcasas: horno industrial (T3); refinería, procesador de minerales y
  ensambladora industrial (T4). Hacen de 8 a 32 operaciones a la vez. Sus cifras están en `BALANCE.md`.
- Dos piezas nuevas, la carcasa industrial y la cuántica; de cada fabricación salen cuatro.
- Al colocar el controlador se ve durante un minuto dónde va cada pieza, y en rojo donde estorba algo. El botón «Plano» del menú lo
  repite y cuenta lo que falta.
- Montada se ve como una sola máquina: su menú se abre desde cualquier pieza, y los cables y las máquinas de al lado valen por toda la cara.
- Si le falta una pieza se para sin gastar ni perder nada, y sigue al reponerla. El controlador solo se rompe agachándose.
- Para los archivos de `blocks/`: `type: multiblock` y `type: frame`, `operations`, `pattern`, `pieces`, `hide-pieces`, `model_whole` y
  `from`, que hereda las recetas de otras máquinas.
- Nota de actualización: nada colocado cambia y los seis archivos nuevos se copian solos. No hay tablas nuevas.

### Fase 4D-2: ocho máquinas que tocan el mundo

- Ocho máquinas nuevas en Machines, con modelo parado y en marcha y menú dibujado: recolector de objetos (T1); minero, colocador,
  usuario mecánico, pescador, recolector de experiencia, alimentador y detector (T2). Sus cifras están en `BALANCE.md`.
- Las cuatro primeras de T2 trabajan por una cara, la que miras al ponerlas; un botón del menú la cambia. Todas menos el detector
  tienen otro para trabajar siempre, con señal de redstone o sin ella.
- El recolector de objetos tiene un filtro de nueve marcas: solo eso, o todo menos eso.
- Con su dueño desconectado se paran, y nunca tocan nada donde él no pueda.
- Para los archivos de `blocks/`: `type: miner`, `placer`, `user`, `fisher`, `collector`, `feeder` y `detector`.
- Nota de actualización: nada colocado cambia y los ocho archivos nuevos se copian solos. La base de datos gana una tabla,
  `u_absorbed`, al primer arranque: para volver a una versión anterior hace falta la copia de antes.

### Fase 4D-1: siete máquinas que trabajan con lo de dentro

- Siete máquinas nuevas en Machines, con modelo parado y en marcha y menú dibujado: reparadora, clasificador y generador de
  bloques (T2); fabricador automático, encantador, desencantador y cervecería (T3). Sus cifras están en `BALANCE.md`.
- La experiencia es un fluido: en el encantador, el desencantador y los tanques que la guardan se mete y se saca con clics en el
  depósito. Izquierdo, un nivel; derecho, sacar uno; con Mayús, todo.
- El fabricador tiene un menú para marcar su patrón, y el clasificador otro con ocho marcas por cara. Marcar no gasta el ítem.
- Para los archivos de `blocks/`: `type: repairer`, `enchanter`, `disenchanter`, `crafter` y `sorter`; `import: brewing`,
  `pick: strict` y `disable-with`.
- El desencantador se apaga solo si está instalado RPGRoll-Enchantments, que ya tiene el suyo.
- Arreglado: `/rpgu machine recover <id>` no sacaba nada de una máquina con el archivo apagado o borrado, aunque los archivos
  decían que sí. Ahora entrega lo que lleva dentro y deja el bloque en su sitio.
- Nota de actualización: nada colocado cambia y los siete archivos nuevos se copian solos. `fluids.yml` no hace falta tocarlo:
  si le falta la experiencia, usa la de serie.

### Fase 4C-2: nueve máquinas y la cadena hasta T5

- Nueve máquinas nuevas en Machines, con modelo parado y en marcha y menú dibujado: pulverizadora, descompactadora y cortadora
  (T2); separadora, centrifugadora, enriquecedora, ensambladora y recicladora (T3), y fabricadora molecular (T5). Cada una es un
  archivo de `blocks/`. Sus recetas están en `BALANCE.md`.
- Todo lo de T4 y T5 se puede fabricar: los 14 materiales, los cables IV y V y el acumulador cuántico en la mesa cuántica, y el
  acumulador estabilizado en la fabricadora molecular.
- `import: stonecutting` y `import: decompression` para las máquinas. Cuando con lo mismo salen varias cosas, el reloj del menú
  elige: clic izquierdo, la siguiente; clic derecho, la anterior (antes solo iba hacia delante).
- `recycle:` en el archivo de una máquina: devuelve parte de lo que cuesta cada pieza de su lista.
- El polvo de carbón y el grafito son más claros: sobre las casillas oscuras de los menús dibujados casi no se veían.
- Nota de actualización: nada colocado cambia y los nueve archivos nuevos se copian solos. Las recetas nuevas llegan solas
  a los archivos ya instalados.

### Fase 4C-1: niveles T4 y T5

- Dos niveles más de energía: T4 (10 000 000 RE de búfer, 10 000 RE/t, 16 000 mB/t de fluidos) y T5 (100 000 000 RE,
  50 000 RE/t, 64 000 mB/t). Bloques, materiales, energía y máquinas aceptan los niveles 1 a 5; las recetas de mesa, 1 a 4
  (no hay mesa T5). Las cifras de T1 a T3 no cambian.
- Cinco dispositivos nuevos: cables de energía IV y V, acumulador cuántico (T4), acumulador estabilizado (T5) y mesa
  cuántica (T4). La mesa cuántica se fabrica en la mesa avanzada y hace las recetas T4 (100 000 RE por defecto, `energy.4`
  en `recipes.yml`). La receta de los otros cuatro llegó en la 4C-2.
- 14 materiales nuevos de T3 a T5 (silicio, grafito, polvos enriquecidos, material de alta densidad, procesador cuántico,
  material trascendental…), con nombre en español, inglés y portugués y arte propio. Sus recetas llegaron en la 4C-2.
- Permisos nuevos `rpgutilities.tier.4` y `rpgutilities.tier.5` (por defecto, todos).
- Nota de actualización: nada colocado cambia. Los cinco archivos nuevos se copian solos a `blocks/`, y los materiales y
  niveles nuevos llegan solos a los archivos ya instalados.

### Arreglos

- El menú de un dispositivo de energía se titula solo con su nombre: «Dispositivo: Generador de carbón» no cabía en la
  barra. La clave es nueva (`menu.device.header`) porque un `lang/` ya instalado conserva la vieja, que deja de usarse.
- `/rpgu trust`, `untrust` y `machine list` encuentran a un jugador que no ha entrado desde que arrancó el servidor (en
  26.3 la caché de nombres no lo tiene), y aceptan su UUID.
- En RPGRoll-Recipes, los fluidos ya no enseñan las recetas de otro fluido: sus iconos comparten modelo y solo cambia el
  tinte, y el recetario los tomaba por el mismo ítem.
- Nota de actualización: nada que migrar ni tocar.

### Dispositivos de la base en YAML

Los 15 dispositivos que la base tenía en código pasan a archivos de `plugins/RPGRoll-Utilities/blocks/`, como las máquinas
desde la 4B-1. Ninguno de los dos plugins está a la venta. Resultados en `QA.md`, «Dispositivos de la base en YAML».

- Un archivo por bloque: los cables I–III, los generadores de carbón, biomasa, lava y combustión, el panel solar, la celda,
  el banco de baterías, el acumulador, la estación de carga y las tres mesas. Llevan sus cifras (RE por tick, combustibles),
  su nombre en tres idiomas y su receta (`craft`). Tipos nuevos de bloque: `cable`, `generator_fuel`, `solar`,
  `generator_lava`, `generator_combustion`, `battery`, `charging_station` y `table`.
- Copiar un archivo con otro nombre crea otro generador, cable o batería con sus propios números. Sin `model`, usa el arte
  del de serie de su tipo.
- Cables, baterías y estación siguen a `tiers` de `energy.yml` salvo que su archivo traiga `transfer` o `capacity`.
- Las tres mesas no se pueden copiar ni quitar: si su archivo falta, está roto, apagado o con otro `type`, se usa el del jar
  y el log avisa.
- Si a un generador de serie le falta una cifra (`re-per-tick`, `re-per-bucket`, `mb-per-tick`), vale la del jar; a una
  copia con otro nombre no, y se omite. Un ítem de `fuels` que la versión de Minecraft no tiene se salta con un aviso en el
  log; el generador se omite solo si no le queda ninguno.
- Nota de actualización: sin migraciones; lo colocado conserva su energía, su inventario y su combustible. Al arrancar se
  copian los 15 archivos a `blocks/` con los valores de fábrica. El `energy.yml` y el `recipes.yml` ya instalados no se tocan:
  las secciones `coal`, `solar`, `lava`, `combustion` y `biomass` de `energy.yml` ya no se usan y el arranque avisa una vez
  por cada una (pasa tus cambios a `blocks/<id>.yml` y bórralas). Si `recipes.yml` trae la receta de uno de estos bloques,
  gana esa: si el `craft` es igual no se dice nada, y si es otro se omite con el aviso «ya tiene otra receta en un archivo
  que se lee antes» (también en `/rpgu recipe validate`). Antes salía como «id no válido o reservado». Los nombres de estos 15 salen de `lang/` y pasan al
  campo `name` de cada archivo, que manda aunque un `lang/` editado aún los traiga.

### Fase 4B-2: fluidos

Líquidos virtuales en mB (1 000 = un cubo) para las máquinas, con tanques, bomba y ocho máquinas nuevas. Ninguno de los dos
plugins está a la venta. Resultados en `QA.md`, «Fase 4B-2».

**En la base**

- `fluids.yml`: agua, lava, agua destilada, crudo, combustible y hierro, oro y cobre fundidos. Se pueden cambiar, quitar o
  añadir, con `/rpgu reload`.
- Tres tanques (16 000, 64 000 y 256 000 mB) y una bomba, como archivos de `plugins/RPGRoll-Utilities/blocks/`. Tipos nuevos de
  bloque: `tank` y `pump`.
- La bomba quita fuentes de agua y lava de su zona. Solo trabaja con su dueño conectado y donde él podría romper un bloque.
- El líquido pasa por las mismas caras que los ítems. Cuánto pasa en cada empuje depende del nivel (`fluid-transfer` en
  `energy.yml`).
- Cubos: cada bloque con depósitos tiene una ranura para el cubo que entra y otra para el que sale. También vale un clic en el
  icono del depósito con el cubo en la mano del menú.
- Generador de combustión (T2): 100 RE/t. El generador de lava admite lava por las caras, además de cubos.
- Con el menú de un dispositivo abierto ya se puede coger y dejar un ítem en el inventario propio con un clic simple. Antes se
  cancelaba todo menos Mayús+clic.

**En las máquinas**

- Ocho nuevas: lavadora de minerales, purificadora, destilador, extrusora, licuadora, solidificadora, refinadora y
  cristalizadora.
- Campos nuevos en `blocks/*.yml`: `fluids` (los depósitos) y, en cada receta, `fluid_inputs`, `fluid_outputs`, `catalyst` (tiene
  que estar, no se gasta) y `extra` (salidas con suerte). Una receta puede no llevar ítems: se elige con un clic en el reloj.
- `max-yield-per-raw` en `recipes.yml` de la base: lo más que puede dar una receta por cada mineral bruto (4).
- Los dos recetarios enseñan los fluidos, los catalizadores y la suerte de cada salida.
- API: `FluidHandler`, `FluidRole` y `TankSpec`; `DeviceType.tanks()` y `acceptsFluid`, `DeviceView.fluids()` y los depósitos de
  `MachineSpec`.

**Nota de actualización**

- La base de datos pasa sola a la versión 2 del núcleo (tabla `u_device_fluid`), con una copia previa en `backups/`
  (solo SQLite). Un jar anterior no abre la base ya migrada: para volver atrás hay que restaurar esa copia.
- Los archivos nuevos (`fluids.yml`, `blocks/` de la base y los ocho de Machines) se copian solos. Lo nuevo de
  `recipes.yml` y `energy.yml` llega solo a los ya instalados. `config.yml` no se toca: a `max-yield-per-raw` le vale el valor de serie.
- El paquete de recursos cambia: hay que volver a publicarlo (`/srp publish`).

### Fase 4B-1: bloques en YAML

Cada máquina de RPGRoll-Utilities-Machines es ahora un archivo de `plugins/RPGRoll-Utilities-Machines/blocks/` que el
dueño del servidor puede cambiar, copiar o borrar. Ninguno de los dos plugins está a la venta. Resultados en `QA.md`,
«Fase 4B-1».

- Un archivo por bloque: tipo, nivel, nombre en tres idiomas, ranuras, receta de fabricación, tiempo, energía y recetas.
  Opcionales: modelo, modelo en marcha y fondo del menú. Copiar un archivo con otro nombre crea una máquina nueva; sin arte
  propio usa el modelo y el fondo genéricos de la base.
- `/rpgu reload` aplica nombres, aspecto y recetas. Crear o borrar archivos y cambiar `enabled`, `type`, `tier` o `slots`
  se aplica al reiniciar, y `/rpgu reload` lo avisa.
- Un archivo borrado no vuelve con las actualizaciones (`blocks/.copied`). Para recuperarlo, quitar su línea y reiniciar.
- `/rpgu blocks validate`: los archivos con problemas, con su motivo. Un archivo roto se omite y los demás cargan; con el
  servidor en marcha, el bloque sigue con lo de antes.
- `config.yml` de Machines: `blocks.energy-multiplier` y `blocks.time-multiplier`, para todas sus máquinas.
- Bajar las ranuras de un bloque no borra nada: lo que queda fuera se esconde y vuelve si las ranuras vuelven. El arranque
  lo avisa y `/rpgu machine recover <id>` lo entrega, también con la máquina colocada.
- El ítem de una máquina cuyo bloque está desactivado, borrado o roto ya no se coloca como bloque del juego (se perdía):
  no se coloca y avisa.
- API: `registerBlocks(plugin)`. `registerMachine` y `MachineSpec` siguen para máquinas hechas en código; `MachineSpec`
  gana el número de salidas.
- Nota de actualización: sin migraciones. Machines ya no lee `machines.yml`: al arrancar copia los cinco archivos de
  serie a `blocks/` con los valores de fábrica. Si habías cambiado `machines.yml`, pasa tus cambios a `blocks/<id>.yml` (y
  las mejoras a `recipes.yml`) y luego borra el viejo. Los nombres de `lang/` de Machines pasan al campo `name` de cada
  archivo.

### Fase 4A: primeras cinco máquinas

Plugin nuevo, **RPGRoll-Utilities-Machines**, que necesita RPGRoll-Utilities. Ninguno de los dos está a la venta ni en la
tienda; la venta llega cuando estén las 41 máquinas. Resultados en `QA.md`, «Fase 4A».

- Cinco máquinas con energía: horno eléctrico (T1), trituradora, fundidora de aleaciones, compactadora y prensa industrial
  (T2). Se fabrican en las mesas, guardan su contenido, su progreso y su energía al romperlas, y tienen modelo apagado y
  encendido.
- Tres mejoras de un nivel: velocidad y eficiencia (T2) y paralelo (T3). Cada máquina tiene cuatro ranuras. Las repetidas
  rinden cada vez menos (`BALANCE.md`).
- Caras: cada lado de una máquina es entrada, salida o está cerrado. La salida pasa sola a la máquina pegada, si los dos
  dueños pueden usar la del otro.
- Menús de máquina y de caras, con fondo dibujado.
- `machines.yml` (en la carpeta del plugin nuevo) con las 58 recetas de las máquinas y las 8 de fabricación. Se aplica con
  `/rpgu reload`. Una receta mala se omite con su motivo, también si con otras daría vueltas creando ítems; un archivo que
  no se puede leer conserva las recetas anteriores.
- El visor básico y RPGRoll-Recipes enseñan las recetas de las máquinas con su tiempo y su energía.
- API: `registerMachine`, `registerRecipes` y `registerTexts`, para que una expansión añada máquinas sin tocar la base.
- Arreglado: el idioma de `config.yml` se aplica desde el arranque, sin esperar a un `/rpgu reload`.
- Nota de actualización: sin migraciones. Si quitas el plugin de las máquinas, las colocadas se quedan quietas con su contenido en la base y vuelven
  al ponerlo otra vez. Mientras no esté, su bloque es una rejilla de cobre normal: si alguien la pica, la máquina queda
  rota y un administrador la recupera con `/rpgu machine recover <id>`.

### Fase 3: recetas y mesas

Todo lo de las fases 1–3 se fabrica sin comandos. Probado en el banco (26.1.2 con bots y 26.3 por RCON) y en el
cliente de Sack (`QA.md`, «Fase 3»). No está a la venta ni en la tienda.

- Tres mesas: tecnológica básica (T1, sin energía), industrial (T2) y avanzada (T3). Una mesa hace sus recetas y las de
  las inferiores. Toma los ingredientes de las 36 casillas del jugador y nunca guarda ítems. El menú enseña lo que
  tienes y lo que falta, y tiene páginas, buscador y botón de acceso. Clic hace una; Mayús+clic, hasta 64.
- La T2 y la T3 son consumidoras de la red: 1 000 RE por receta T2 y 10 000 por receta T3. Conservan su RE al romperlas.
- La primera mesa se hace en la mesa de trabajo vanilla.
- Nuevo `recipes.yml` con las 45 recetas de las mesas (22 T1, 16 T2 y 7 T3). Una receta mala se omite con su motivo y
  las demás siguen; un archivo que no se puede leer conserva las recetas anteriores. `/rpgu recipe validate` y
  `/rpgu reload`.
- Visor básico de recetas (`/rpgu recipes` y sección del menú): cómo se hace con clic izquierdo y para qué sirve con
  clic derecho. Si está RPGRoll-Recipes y el jugador tiene `rpgrollrecipes.use`, se abre su visor.
- RPGRoll-Recipes recibe las 106 recetas (mesas, primera mesa y compresión) como fuente `RPGRoll-Utilities`.
- Permiso `rpgutilities.recipe.<id>` por receta, permitido salvo que se niegue, también para la primera mesa y la
  compresión. El Crafter vanilla no lo comprueba.
- Las claves de las recetas vanilla pasan de `rpgroll_utilities:` a `rpgroll-utilities:`. Se vuelven a registrar tras
  cada `/minecraft:reload`.
- Los menús de Utilities se cierran al desactivar el plugin (`/bukkit:reload`), así que nadie puede sacar sus iconos.
- Los menús de un dispositivo y de una mesa se cierran con un aviso si el jugador está muerto, en otro mundo o a más de
  8 bloques (por ejemplo, tras un `/tp`).
- Fondos dibujados para los siete menús (familia «forja»), en el pack del jar. `menus.pack: auto` los usa cuando
  SackResourcePack registra el pack.
- Arte de las tres mesas.
- `dust_diamond` y `dust_obsidian` pasan a nivel 2 en `materials.yml`.
- Nota de actualización: sin migraciones. Ficheros nuevos o cambiados: `recipes.yml` (nuevo) y `menus.pack` en
  `config.yml`. Un `materials.yml` que ya exista no se modifica: la mesa necesaria la decide `recipes.yml`, así que esa
  copia solo conserva el nivel anterior en el ítem. Un `lang/` editado a mano tapa los textos que cambiaron. Las
  recetas de compresión de la fase 2 que los jugadores tengan en el libro se pierden de él al entrar, con una línea
  ERROR de vanilla por receta.

### 0.2.0

Fase 2: energía (RE) y materiales. No está a la venta ni en la tienda. El jar de desarrollo aún dice 0.1.0 en
`plugin.yml` y en `build.gradle`; el número se sube al publicar.

- Energía RE con tres niveles (`energy.yml`): T1 10 000 RE y 100 RE/t, T2 100 000 RE y 500 RE/t, T3 1 000 000 RE y
  2 000 RE/t. La red reparte cada 10 ticks: primero de productores a consumidores, por prioridad y por turnos; los
  almacenes cubren lo que falta y guardan lo que sobra. La energía se conserva y un dispositivo comparte su tope de
  entrada y salida entre todas sus redes.
- Cables T1–T3 (barrera con brazos dibujados en un solo display; se rompen de un golpe en supervivencia y sueltan un
  ítem normal que se apila). Límites propios: 2000 por jugador y 256 por chunk.
- Generadores T1: carbón, solar, lava (con cubos) y biomasa. Baterías: celda T1, banco T2 y acumulador T3.
- Estación de carga y batería portátil. La carga de la batería vive en la base (`u_item_energy`) por el UUID del ítem.
  Se guarda en el volcado periódico y también en cada guardado inmediato de un dispositivo (descarga del chunk, cierre
  del menú y rotura), así que una caída no crea RE.
- Medidor de energía y `/rpgu admin energy set|add` y `/rpgu admin network inspect`.
- Dos piezas de dueños distintos solo se unen si cada dueño puede usar la otra: PUBLIC en las dos o TRUSTED con
  confianza mutua. Dar o quitar confianza une o separa en el ciclo siguiente.
- 30 materiales técnicos (`materials.yml`) y bloques comprimidos x1–x5 de seis bases, con recetas 3×3 y de una casilla
  que funcionan en la mesa (también con mayúsculas+clic) y en el crafter. Los ítems de Utilities no sirven en recetas
  ni usos vanilla.
- Arte steampunk para todos los dispositivos y materiales (paquete en `resourcepack/`).
- El portador de los dispositivos es una rejilla de cobre encerada (los cables usan una barrera), que deja pasar la luz
  hasta el modelo. La mano secundaria ya no actúa sobre un dispositivo. Un dispensador no puede inundarlo y un panel
  solar no produce con otro portador (o una rejilla de cobre encerada) en su columna. Nombres y descripciones sin
  cursiva.
- Nota de actualización: migración `energy` versión 1 (tabla `u_item_energy`), automática. Ficheros nuevos:
  `energy.yml` y `materials.yml`. `/rpgu reload` aplica el intervalo y la pérdida de la red; la capacidad y la
  transferencia de los niveles (también la de los cables) y los generadores se leen al arrancar, así que cambiarlas
  pide reiniciar el servidor. `materials.yml` también pide reinicio.

### 0.1.0

Primera versión del núcleo (fase 1). No está a la venta ni en la tienda.

- Dispositivos con bloque portador vanilla y modelo en un ItemDisplay. El contenido vive solo en la base y viaja
  ligado al UUID del ítem al romper. Colocar el ítem es un UPDATE condicional: una copia solo se coloca una vez.
- Diario de roturas con conciliación al arrancar (REVERT/APPLY), re-ligadura de filas obsoletas y rechazo de copias
  (`device.copy-rejected`).
- Base SQLite o MySQL con migraciones por módulo, volcado periódico (`storage.yml`, 30 s) y guardado al cerrar el
  menú o salir.
- Planificador único con presupuesto por tick y degradación por MSPT.
- `/rpgu` (alias `rpgu`):
  - jugador: menú, estado, trust y untrust;
  - admin: menú, reload, give, inspect, debug, performance, modules, integrations, validate, backup,
    restore, machine list/remove/recover y audit.
- Protección contra pistones, explosiones (`security.yml`), tolvas y cambios de bloque. Acceso PRIVATE, TRUSTED o
  PUBLIC.
- API pública (`UtilitiesApi`) y eventos `DevicePlaceEvent` y `DeviceBreakEvent`.
- Dispositivo de diagnóstico `debug_buffer`, solo con `debug.test-devices: true`.
- Idiomas es, en y pt_BR.
- Requiere RPGRoll-Lib 1.1.13 o superior y Paper 26.1.1 o superior (probado en 26.1.2-74 y 26.3-262).
- Volcado sin tirones: bytes por ranura en caché e inventario sucio aparte (re-medido: ~1–17 ms con 1200 llenos).
- Estados `ON`/`OFF` con comillas en los idiomas (antes salía «state.OFF»).


### Documentación
- 2026-11-25: diseño (`docs/superpowers/specs/2026-11-25-rpgroll-utilities-design.md`) y documentos de
  la Fase 0: PROJECT_PLAN, ARCHITECTURE, FEATURES, COMPATIBILITY, DEVELOPMENT_STATUS, BALANCE, SECURITY
  y CHANGELOG.

## Guía de actualización

Se completa con la primera versión publicada. Regla fija: antes de cada actualización con migración de
esquema, el plugin hace una copia automática de la base en `backups/`.
