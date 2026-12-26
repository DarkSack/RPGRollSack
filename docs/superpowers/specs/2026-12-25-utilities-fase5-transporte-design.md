# RPGRoll Utilities, fase 5: transporte — diseño (2026-12-25)

Aprobado por Sack el 2026-12-26. Parte del diseño general `2026-11-25-rpgroll-utilities-design.md`. Lo que aquí no se dice sigue como en él y en los de la fase 4.

La fase va en tres partes. Este documento fija el reparto y diseña entera la **5A, objetos**. La 5B y la 5C tendrán el suyo.

| Parte | Contenido |
|---|---|
| **5A · Objetos** | Tubería, extractor, insertador, nodo de transferencia, filtros, interruptor, medidor y conexión con cofres |
| 5B · Fluidos y experiencia | Conducto de fluidos, de experiencia y universal, y válvula |
| 5C · Lejos y señales | Transmisor y receptor inalámbricos, conector dimensional, puente de red y cable de señales |

RPGRoll-Utilities-Transport sale a la venta al acabar las tres, como dice `PROJECT_PLAN.md`.

## 1. Intención

Hoy dos máquinas solo se pasan cosas si están pegadas, y lo que sale de la última hay que sacarlo a mano. Con las tuberías, una fábrica
se reparte por la base, se alimenta de los cofres que el jugador ya tiene y deja en ellos lo que hace.

Es para quien compró la base y Machines y ya tiene varias máquinas. Transport es un producto aparte y sirve también sin Machines, para
mover objetos entre cofres.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Unir máquinas y cofres a distancia, con las mismas caras de entrada y salida que ya tienen las máquinas.
- Decidir qué va a dónde sin aprender un lenguaje: marcas, prioridad y poco más.
- Saber por qué algo no se mueve.
- Que ni un corte brusco del servidor duplique o pierda objetos, tampoco en un cofre del juego.

**No objetivos**
- Tolvas, soltadores, hornos del juego y cajas de shulker colocadas: ni se leen ni se llenan. Una caja de shulker sí viaja como objeto.
- Ver los objetos recorrer la tubería.
- Canales o colores dentro de una misma red: para separar cosas se hacen dos redes.
- Cargar chunks. Lo que está en uno sin cargar no participa.
- Un almacén propio: es la fase 6.
- Bedrock.

**Antiobjetivos** (aunque funcione, sería un fracaso)
- Que sirva para sacar cosas de un cofre que el dueño de la tubería no podría abrir y romper.
- Que una máquina se quede atascada porque la tubería la llenó de lo que no tocaba.
- Que una base grande con todo quieto gaste tiempo del servidor.

## 3. Restricciones

- Las de la fase 4: SQL solo en su hilo, ninguna tarea por dispositivo, `…utilities.api` solo crece, solo la API pública de Paper 26.1.1
  o posterior.
- El código va en la base y Transport trae archivos, recetas, textos y arte, como Machines. Transport necesita la versión de la base que
  salga con ella; con una anterior se apaga con un mensaje claro.
- Todo menú lleva su fondo dibujado.
- Desplegar en main y los precios se preguntan.

## 4. Enfoques considerados

**Con qué se conecta** (elegido por Sack el 2026-12-25)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **También cofres y barriles del juego (elegido)** | Extractor e insertador trabajan con el almacén que ya existe | El cofre lo guarda Paper y la máquina, nosotros: hay que casarlos tras una caída (sección 7) |
| Solo un cofre propio | Se adelanta uno de la fase 6 | Hay que pasarlo todo a mano desde los cofres de siempre |

Sustituye a «cofres y tolvas, no» (fase 4A, 2026-12-02) solo en los cofres y solo a través de una tubería. Una máquina pegada a un cofre
sigue sin tocarlo.

**Cómo se mueven los objetos** (elegido por Sack el 2026-12-25)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **Al instante (elegido)** | La red saca de un extremo y deja en otro en el mismo paso, como la energía. No hay nada dentro de la tubería: romperla no pierde nada y pesa poco |
| Viajan tramo a tramo | Más vistoso, pero cada tubería guarda contenido, pesa bastante más y hay más momentos en los que una caída pierde algo |

**Cómo entra en lo que ya hay** (decisión mía)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **La red como vecina (elegido)** | Donde una máquina busca hoy la que tiene pegada, una cara que da a una tubería responde con los destinos de su red. Todo lo que ya empuja (máquinas, clasificador, minero, recolectores…) funciona sin tocarlo |
| Un motor aparte que saca y mete | Repite las reglas de caras, dueños y guardado, y habría dos formas de mover un ítem |

## 5. Las piezas

| Id | Nivel | Qué es |
|---|---|---|
| `pipe_item` — Tubería de objetos | T1 | Une. Como un cable: se rompe de un golpe, se apila y dibuja sus brazos |
| `extractor` — Extractor | T1 | Saca del cofre que tiene delante hacia la red: 16 objetos cada medio segundo |
| `inserter` — Insertador | T1 | Deja en el cofre que tiene delante lo que llega por la red |
| `transfer_node` — Nodo de transferencia | T2 | Extractor e insertador a la vez en un bloque, y saca 64 |
| `filter_advanced` — Filtro avanzado | T2 | Una tarjeta que se pone dentro de los tres anteriores |
| `transport_switch` — Interruptor | T1 | Un tramo que se abre y se cierra con un clic o con redstone |
| `flow_meter` — Medidor de flujo | T1 | Un aparato de mano: clic en una tubería y enseña su red |

Ninguna gasta energía. Los números van en sus archivos de `blocks/`.

```
[Cofre]─Extractor════tubería════[Trituradora]════tubería════Insertador─[Cofre]
```

**Las máquinas no necesitan extractor ni insertador.** Una cara en salida que toca una tubería saca a la red lo terminado; una cara en
entrada recibe. Una de varios bloques vale por cualquiera de sus piezas.

**Lo que pide el catálogo y no es una pieza:**
- `filter_basic`: viene dentro del extractor, el insertador y el nodo.
- `distributor`: es el modo de reparto (sección 6).
- `sorter`: el clasificador de Machines ya existe y funciona con tuberías. Quien no lo tenga marca los insertadores.
- `network_config`: prioridad, turnos, reparto equilibrado, listas, cantidad, componentes, redstone, acceso y sentido están en los menús.
  Los canales, no (sección 2).
- `transport_fx`: un destello pequeño donde sale y donde entra, solo para quien esté cerca, con tope, apagable, y que se quita el primero
  si el servidor va justo.

## 6. Cómo se comporta

**La red.** Tuberías vecinas se unen, con lo que toquen sus lados. Vale la regla de los cables: dos piezas solo se unen si el dueño de cada
una puede usar la otra. Además, el dueño del origen y el del destino tienen que poder usarse entre sí. Las redes se rehacen solo al poner,
quitar o cambiar algo, nunca en cada tick, y no se guardan.

**A dónde va cada cosa.** Entre los destinos que la admiten y tienen hueco:
1. Los de mayor prioridad. Las máquinas tienen prioridad normal; un insertador se pone en alta, normal o baja. En baja hace de sobrante:
   recibe lo que nadie más quiso.
2. Con la misma prioridad, por turnos. En un extractor o un nodo se puede elegir «equilibrado»: va al destino que menos tiene de eso.

Nada vuelve al cofre ni a la máquina de donde salió. Si no cabe en ningún sitio, se queda donde estaba.

**Que una máquina no se atasque.** Por tubería, una máquina de recetas solo admite un ingrediente si hay una receta suya que use todo lo
que ya tiene dentro y además ese. Si tiene una receta elegida, solo cuentan los de esa. Y deja sitio para los que falten: cuando la receta
pide varios, cada uno ocupa una sola ranura. Pegadas o a mano sigue como hasta ahora, y lo que se procesa solo, sin otro ingrediente, también. Las mejoras no entran por tubería.

**El filtro básico.** Nueve marcas que no gastan el objeto y un botón: solo estas, o todas menos estas. Es el mismo del recolector.

**El filtro avanzado.** Con la tarjeta puesta: 27 marcas; en cada una se elige si el nombre, los encantamientos y el desgaste tienen que
coincidir; y una cantidad. En un extractor significa «deja siempre N en el cofre»; en un insertador, «no pases de N». Al quitar la tarjeta,
las marcas de más dejan de contar y vuelven si se repone.

**Redstone.** Extractor, insertador y nodo: siempre, solo con señal o solo sin señal. El interruptor, además, con un clic. Cerrado, parte
la red en dos.

**Colocar.** Puesto contra un cofre, mira al cofre; si no, hacia donde mira el jugador. Se gira desde el menú. Un cofre doble cuenta como
uno. Valen cofres, cofres trampa, cofres de cobre y barriles.

**El medidor.** Clic en una tubería: qué extremos tiene la red, cuánto movió cada uno en el último minuto y, en los parados, por qué: vacío,
sin sitio, el filtro no lo deja, sin señal, sin permiso, sin cofre delante o chunk sin cargar. Los menús del extractor, del insertador y
del nodo dicen lo mismo de sí mismos.

**Romper.** Una tubería o un interruptor sueltan un ítem que se apila. Extractor, insertador y nodo llevan consigo sus marcas y su tarjeta,
como una máquina.

**Permiso sobre el cofre.** Se pregunta a las protecciones si el dueño de la pieza podría romper el cofre, que es lo que ya preguntan el
minero y la bomba. Es más estricto que abrirlo, y así vale para todos los plugins de protección. Se pregunta al colocar, al girar y cada minuto si el dueño está conectado. Sin él vale la última respuesta, para que la
fábrica no se pare al salir; sin ninguna respuesta afirmativa, no trabaja. No se tocan un cofre cerrado con llave ni uno de botín que nadie
ha abierto.

**Límites.** Tuberías e interruptores gastan el límite de los cables. Extractores, insertadores y nodos llevan uno propio en `config.yml`,
300 por jugador y 64 por chunk, para no comerse el de las máquinas.

**Cuando no hay nada que hacer.** Un extractor que no mueve nada espera cada vez más, hasta dos segundos, y vuelve al ritmo normal en
cuanto mueve algo.

## 7. Que un cofre del juego no duplique ni pierda

Entre dos máquinas ya está resuelto: los dos lados se guardan en la misma transacción. Un cofre lo guarda Paper cuando toca, a veces
minutos después. Tras una caída, el cofre puede volver más atrás que nuestra base, o al revés.

**La idea: manda la base, y el cofre se pone al día.**
- Cada cofre que usa una tubería lleva una marca nuestra en sus propios datos, que Paper guarda junto con su contenido: un identificador, el
  número del último movimiento y los movimientos que la base aún no ha confirmado.
- La base guarda los movimientos (cofre, número, qué objeto, cuántos, si entra o sale) en la misma transacción que el otro lado, sumados por
  segundo.
- Al cargar el cofre se comparan los números. Si va **por detrás**, se le repiten los que le faltan. Si va **por delante**, se deshacen los
  que la base no llegó a guardar.
- Un cofre doble son dos mitades, cada una con su marca, porque pueden estar en chunks distintos.
- Un cofre que vuelve sin marca, donde la base recuerda movimientos desde el primero, es uno que se empezó a usar después de su último
  guardado: se le repiten todos. Al romper o quitar un cofre, la base olvida los suyos, para que uno nuevo en ese sitio no los herede.
- Mientras un cofre no se ha comparado, las tuberías no lo tocan y un jugador no puede abrirlo. Son instantes, al cargar el chunk.
- Lo que ya no se pueda repetir o deshacer (un jugador lo sacó en ese segundo) no se inventa: se anota en la auditoría.

Los movimientos viejos se borran cuando es seguro que el cofre ya se guardó.

**Lo que no cubre.** Lo que un jugador mueva a mano justo antes de una caída sigue siendo cosa del juego, como hoy. Y si
otro plugin reemplaza un cofre sin avisar y después hay una caída, al nuevo se le pueden aplicar movimientos del anterior; se anota en la
auditoría.

**Es lo primero que se construye y se prueba**, porque todavía no está comprobado en un servidor. Si no saliera, no se sigue: vuelvo a Sack
con lo encontrado.

## 8. Cambios en la base

- `BlockFile`: los tipos `pipe`, `extractor`, `inserter`, `transfer_node` y `switch`.
- El grafo de los cables sirve para las dos redes; no se copia.
- `ItemPusher`: una cara que da a una tubería responde con los destinos de su red, ya ordenados.
- `MachineType`: qué ingrediente admite cuando llega por tubería.
- `Front`: valer también para piezas que no son máquinas, y mirar al cofre contra el que se coloca.
- `FilterMenu` y `Samples`: que sirvan para más que el recolector.
- Una migración con la tabla de movimientos de los cofres, y el servicio que los compara al cargar.
- Un límite propio por tipo de dispositivo.
- `/rpgu network inspect` y el visor de recetas, con las piezas nuevas.

## 9. Arte

Con la skill minecraft-models: la tubería (un núcleo y seis brazos, más gruesa que el cable y de otro color), el interruptor abierto y
cerrado, extractor, insertador y nodo parados y en marcha, con el sentido claro de un vistazo, el medidor y la tarjeta. Cuatro menús con
fondo dibujado: extractor, insertador, nodo y red.

## 10. Pruebas

- **Unitarias:** unir y partir redes; ciclos; prioridad, turnos y equilibrado; dueños con y sin confianza; el origen nunca es destino; cada
  máquina del catálogo con todos sus ingredientes mezclados en una tubería, sin atascarse; filtros; cantidades; cofres simples y dobles;
  cofre por detrás, por delante, igual, sin marca, nuevo y reemplazado.
- **Banco con bots:** de cofre a cofre pasando por tres máquinas; 10 000 transferencias con reinicio a mitad, contando cada objeto; veinte
  `docker kill`, diez con el guardado del mundo forzado en momentos distintos; cofre doble entre dos chunks con uno sin cargar; un cofre ajeno
  y otro en terreno de GriefPrevention; cofre con llave y de botín; un jugador con el cofre abierto mientras se mueve; pistones, explosión y
  WorldEdit; actualizar desde la 1.0.0 sin perder nada.
- **Rendimiento:** 1 000 tuberías y 100 extremos trabajando. El MSPT no sube más de 2 ms sobre el mismo mundo sin ellos, y con todo quieto no
  se nota. Poner o quitar una tubería en esa red, 5 ms como mucho.
- **Cliente 26.3:** colocar contra un cofre, los modelos de todos los lados y de noche, y los menús.

## 11. Decisiones

**De Sack (2026-12-25):** conectar con cofres, y al instante.

**Mías, que Sack puede cambiar al aprobar:**
1. Tres partes: objetos, fluidos y experiencia, y lo inalámbrico.
2. Ninguna pieza de transporte gasta energía.
3. Las máquinas se conectan sin piezas extra; extractor e insertador son solo para cofres.
4. Extractor 16 y nodo 64 objetos cada medio segundo. Lo que sale de una máquina no tiene tope.
5. El filtro básico y el reparto van dentro de las piezas, y el clasificador de Transport se quita del catálogo.
6. Sin canales dentro de una red.
7. Con el dueño desconectado, la fábrica sigue.
8. Tocar un cofre pide permiso de romper, no solo de abrir.
9. Cajas de shulker colocadas, hornos del juego y tolvas, fuera.
10. Una máquina solo recibe por tubería ingredientes que combinen con lo que ya tiene.

## 12. Tamaño y orden

La 5A es un proyecto, con un solo plan:
1. Los cofres: marca, tabla, comparación al cargar y los cortes en el banco. Es lo arriesgado.
2. La red y el reparto, con la tubería, el extractor y el insertador, hasta la cadena completa en el banco.
3. Nodo, filtro avanzado, interruptor y medidor.
4. Arte, menús, recetas, banco completo, cliente y documentos.

No se publica ni se despliega al acabar la 5A: queda en GitHub hasta tener la 5B y la 5C.

## 13. Lo que se deja al constructor

- Recetas de fabricación, dentro de `BALANCE.md`. La tubería tiene que ser barata: cuatro por fabricación, como el cable.
- Cuánto se guardan los movimientos viejos y cómo se agrupan, midiéndolo con el autoguardado de Paper.
- Nombres de clases y sitio exacto de cada botón.
