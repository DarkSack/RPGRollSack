# RPGRoll-Vehicles — Historial de cambios

## 1.0.2 — 2026-12-30

- Las grúas, las horquillas y los demás ganchos avisaban a los otros plugins de que habían roto un bloque antes de comprobar si podían llevárselo.
  Con la bodega llena o sin energía, un elevador de RPGRoll-Extras soltaba su objeto y seguía en pie. Ahora avisan lo último.
- Un bloque que da su propio objeto al romperse, como ese elevador, ya no viaja además en la bodega: antes salían dos.
- Una caja de shulker ya no entra en otra al volcar o al descargar con el brazo, igual que en el juego.
- El límite de máquinas por chunk mira el chunk donde se coloca, no el del jugador: desde el de al lado se podía pasar, o se negaba sin motivo.
- El permiso `rpgvehicles.limit.*` impedía colocar ninguna. Ahora solo cuentan los que llevan número, y sin ellos manda `config.yml`.
- Las máquinas que rompen obsidiana pican también las menas de RPGRoll-Items que piden pico de diamante.
- Quitar del archivo de una máquina la ranura de una herramienta ya instalada la dejaba parada y llenaba el registro de errores. Ahora sigue andando sin
  ella y la herramienta se puede sacar en el menú de módulos.

Se cambia el jar y se reinicia; no migra nada.

## 1.0.1 — 2026-12-29

- Las máquinas largas responden al clic en todo su largo, no solo en la cabina: subir, abrir el panel y recoger valen también
  desde la parte de atrás. Son 34 de las 64, coches incluidos.
- Un `/kill` sobre entidades sueltas, o un plugin de limpieza que se lleve parte de una máquina, dejaba un doble que no respondía y no se podía
  recoger. Ahora el resto se quita y la máquina vuelve entera, en su sitio y con su carga.

Se cambia el jar y se reinicia; no migra nada.

## 1.0.0 — 2026-12-29

Primera versión en la tienda. Necesita RPGRoll-Utilities 1.2.0 y RPGRoll-Lib 1.1.20 o posterior. RPGRoll-Machines no cambia.

- Perforadora ligera (T1): se fabrica, se coloca con un clic y se conduce con W, A, S y D. Hace túneles de dos por dos y lo que pica va a
  su bodega. Cada bloque cuesta energía RE según su dureza.
- Doce máquinas de movimiento de tierras: aplanadora, excavadora hidráulica, miniexcavadora, cargadora frontal, retroexcavadora, motoniveladora,
  compactadora, rodillo vibratorio, zanjadora, dragalina, excavadora de ruedas y excavadora de orugas.
- Nueve máquinas forestales y de demolición: taladora industrial, procesadora forestal, trituradora de madera, desbrozadora, excavadora
  forestal, autocargador, arrastrador, máquina de demolición y cortadora de concreto.
- Talar: al tocar un árbol se lo lleva entero, hojas incluidas, y con el brote en la bodega planta otro igual. No toca los de al lado ni derriba
  casas de troncos: sin hojas que hayan crecido solas, solo quita lo que alcanza. Si se queda sin energía o sin sitio, después sigue con el mismo.
- Once máquinas de transporte: camión minero, dumper articulado, cargadora de mina, transportador subterráneo, camión cisterna, tractor industrial,
  transportador de carga, carretilla elevadora, manipulador telescópico, tren minero y vagoneta minera.
- Volcar: mira hacia la caja y pulsa Espacio. Va a la máquina o al cofre que tenga detrás, o al suelo, y se apaga al vaciarse.
- Líquidos: la bomba llena o vacía el depósito con otra máquina, con los depósitos de Utilities o con el agua y la lava del mundo. El sentido se
  cambia en el panel. El motor de combustible quema lo que lleve.
- Remolque: mira hacia el enganche y pulsa Espacio para enganchar y soltar. Hasta seis en fila. Marcha atrás el remolque se endereza solo.
- Horquillas: levantan un cofre, barril, tolva o caja de shulker con lo de dentro y lo posan donde miras. Mientras tanto no se puede sacar nada de él.
- El tren minero y su vagoneta andan por las vías del juego, con sus curvas y cuestas.
- Ocho máquinas de elevación: grúa móvil, grúa de orugas, brazo articulado, manipulador industrial, camión con cabrestante, plataforma elevadora,
  grúa torre y grúa pórtico. Las dos últimas son fijas.
- Izar: un Espacio coge lo que miras y otro lo posa donde miras. Valen cofres llenos, cubos de bloques iguales de hasta 3×3×3 y máquinas enteras
  sin nadie dentro, de nivel igual o menor. El gancho también va en las excavadoras y en la dragalina.
- Cabrestante: un cable de 24 o 40 bloques que saca a otra máquina de un pozo o, echado a un bloque, tira de la propia.
- Plataforma: mantén Espacio para subir hasta 8 o 15 bloques y mira abajo para bajar. Desde arriba se pica y se coloca con las manos.
- Quien baja de una máquina alta aparece en la azotea de al lado, si la hay, o al pie de la máquina.
- Ocho máquinas de infraestructura: pavimentadora, colocadora de bloques, colocadora de tuberías, niveladora láser, bomba de concreto, mezcladora
  de concreto, perforadora de pilotes y zanjadora industrial.
- Colocar: Espacio elige el primer bloque de la bodega que sirva y la máquina lo va poniendo mientras avanza: calzadas de cinco o siete de ancho, muros
  de tres o seis de alto, suelos, puentes sobre un foso y pilotes de doce o veinticuatro de hondo, también bajo el agua. Si se acaba, se apaga.
- Tuberías y cables de Utilities: sobre el suelo, en el fondo de una zanja o enterrados sin abrirla. En las curvas no queda ninguna pieza suelta.
- Concreto: la mezcladora lo hace con arena, grava, tinte y agua y lo vuelca por la canaleta; la bomba lo vierte con su brazo y llena un hueco desde el
  fondo hasta donde se apunta.
- Nivelar a láser: la altura es la de donde se enciende, y corta y rellena a ella.
- Diez plantas de procesamiento: trituradora de mandíbula, trituradora de impacto, molino industrial, criba vibratoria, lavadora móvil, separadora
  magnética, separadora centrífuga, fundidora móvil, planta de refinación y clasificadora automática.
- Procesar: hacen las mismas recetas que las máquinas fijas de Utilities, con su mismo gasto, varias a la vez. Necesitan RPGRoll-Utilities-Machines.
  Apárcala con un cofre delante y otro detrás, enciéndela con Espacio o desde su panel y sigue sola aunque te bajes.
- La bodega de una planta tiene dos mitades, la de lo que entra y la de lo hecho, y dos depósitos. Una planta puede entregar a otra que tenga detrás.
- Clasificar: lleva cada cosa al cofre cercano que ya tenga de lo mismo; lo demás sale por la cinta de detrás.
- Maquinistas: con RPGRoll-Workers puesto hay un oficio nuevo, `machinist`. En la bodega de una planta se elige con el botón del casco de qué cofre
  toma y en cuál deja, y el maquinista que contrates le lleva material, la enciende y la vacía, también contigo desconectado. No hacen falta cintas ni
  cofres pegados. Las plantas también las atiende de quien confíe en ti. Workers no cambia y sigue siendo opcional.
- Perforistas: otro oficio, `driller`. Aparca una perforadora mirando a la roca, elige en su panel el largo, las galerías y el cofre de descarga, y el
  perforista que contrates la conduce: cava, descarga y vuelve, contigo conectado. Rodea lo que no puede romper, la lava, los pozos y las zonas protegidas.
- Taladores: otro oficio, `feller`. Conduce la Taladora industrial por la zona que elijas en su panel: busca los árboles, rodea lo que haya en medio, los
  tala enteros, replanta y descarga, y sigue con los que crezcan. No toca casas ni troncos sueltos.
- Excavadores: otro oficio, `digger`. Aparca una excavadora, elige en su panel el largo, el ancho y la hondura, y el excavador que contrates abre el hoyo con
  el brazo, capa a capa, deja una rampa para salir y descarga. No destapa agua ni lava, y deja lo protegido y lo que su cabezal no puede quitar.
- Asfalto: un bloque nuevo, sin quitar ninguno del juego. Sale de la mesa de fabricar o, en más cantidad, de la mezcladora con el tambor de asfalto
  y crudo. La pavimentadora lo pone entero, gasta dos losas por bloque y deja rampas de medio bloque en las cuestas.
- Carreteras: las máquinas de ruedas corren más y gastan menos sobre asfalto, concreto y tierra apisonada. Se cambia en `config.yml`.
- Cuatro coches: utilitario, deportivo, camioneta y furgoneta. Hasta 20 bloques por segundo en carretera y mucho menos en el campo. Llevan acompañantes
  (tú eliges en el panel si suben tus conocidos, todos o nadie), bocina con Q, y se pintan con un clic de tinte.
- Módulos de coche: ruedas de calle, deportivas y de rally, y alerón.
- Pintalíneas: pinta rayas continuas, discontinuas o dobles, en blanco o amarillo, mientras avanza. Sin tocar el volante va recta.
- Rodillo de pintar: a mano, flechas, pasos de peatones, líneas de pare y plazas de aparcamiento, en tres colores, y borra. Lo pintado se va con su suelo.
- En tercera persona la cámara se aleja según el tamaño de la máquina.
- 166 módulos en 15 ranuras, y casi todos se ven puestos: taladros, hojas, palas, rodillos, brazos, cabezales de brazo, ruedas, orugas, motores,
  baterías, impulsos, refrigeración, almacenes, luces, techo, laterales, chasis y accesorios.
- El brazo y su cabezal son dos piezas distintas, y la cabina gira con ellos. Se maneja de cuatro formas, que se cambian en el panel (clic, la
  siguiente; clic derecho, la anterior) y se guardan con cada máquina:
  - Palada a palada, la de serie: cada Espacio da una palada donde miras y el brazo se recoge. Mantenido, da una tras otra.
  - Mantener: cava donde miras mientras mantienes Espacio.
  - Palancas: Espacio pasa de conducir al brazo. A y D giran, W y S acercan o alejan, la mirada sube o baja y el clic muerde. El panel, con F.
  - Cargar y volcar: una pulsación llena el cucharón y la siguiente lo vuelca donde miras: el suelo, un cofre, barril, tolva o caja de shulker que
    puedas abrir, u otra máquina que puedas usar.
- Luces delanteras y traseras. Alumbran de verdad para quien está cerca, se encienden solas de noche y bajo tierra, y se pueden dejar fijas o
  apagadas desde el panel. Las traseras brillan más al frenar.
- Calor: excavar calienta la máquina. Caliente va más despacio y al llegar a 100 para hasta enfriarse.
- Accesorios: aserradero, que convierte los troncos en tablones al recogerlos, horno de a bordo, filtro de escombro, ponedor de antorchas, soporte vital, visor nocturno, engrasador, placa solar y escáner de
  mineral, que da la dirección pero nunca el sitio exacto.
- Caldera de biomasa: quema los troncos, las hojas y los brotes de la bodega.
- Las herramientas sin brazo se encienden y se apagan con Espacio o desde el panel, y siguen solas hasta que se apagan o baja el piloto. Marcha atrás no pican.
- Nitro: con el módulo puesto, mantener Ctrl da 1,8 veces la velocidad por 60 RE más por tick.
- Muelle de vehículos: a menos de cuatro bloques, recarga el vehículo parado, vacía su bodega y pasa lo que saca a las máquinas y tuberías
  pegadas a él.
- Vista del piloto: en muchas máquinas la carrocería tapaba más de la mitad de la vista en primera persona. Un botón del panel recorre seis formas de
  verla: con un borde bajo de la cabina (la de serie), despejada, solo la herramienta, solo el borde, nada o todo. Los demás la ven siempre entera, y se
  guarda con cada máquina.
- Panel, bodega y módulos con menús dibujados. Se abren con F o con un clic; un ajuste para girar con la mirada.
- Cada bloque pasa por las protecciones como si lo rompiera el piloto. Nunca se rompen los irrompibles, los que guardan algo, los
  dispositivos de Utilities ni los de `digging.deny`.
- Un corte del servidor no pierde ni duplica minerales: lo picado se apunta en el chunk y en la base, y se cuadra al volver.
- Todas las máquinas y módulos se editan en `vehicles/*.yml` y `modules/*.yml`, y se pueden crear nuevos: ver `YAML.md`.
  `/rpgvehicles reload` los aplica sin reiniciar. Un archivo mal escrito se omite con un aviso que dice qué le pasa.
- `/rpgvehicles` dice dónde están los tuyos. Con `rpgvehicles.admin`: `list <jugador>`, `recover <id>` y `reload`.
