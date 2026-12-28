# RPGRoll Utilities, fase 6: almacenamiento — diseño (2026-12-28)

Pendiente de la aprobación de Sack. Parte del diseño general `2026-11-25-rpgroll-utilities-design.md` y de los de la fase 5. Lo que aquí no se dice
sigue como en ellos.

La fase va en tres partes. Este documento decide cómo funciona la fase entera y diseña la **6A** al detalle. La 6B y la 6C tendrán el suyo, que
concreta lo de aquí sin cambiarlo.

| Parte | Contenido |
|---|---|
| **6A · Almacenes** | Cofres mejorados, cajones, barril, controlador de cajones, tanque de experiencia y papeleras |
| 6B · Discos y terminal | Unidad de discos, ocho discos, terminal, terminal inalámbrica con su transmisor y monitor |
| 6C · Pedidos | Procesador de fabricación: la red fabrica lo que se le pide, con mesas y máquinas |

RPGRoll-Utilities-Storage sale a la venta al acabar las tres.

## 1. Intención

Guardar muchísimo en poco sitio, tenerlo todo a mano desde un menú y pedir algo que no existe para que la fábrica lo haga. Es para quien ya
tiene Transport y una sala de cofres que se le queda pequeña.

El plan de noviembre es anterior al indexador. Hoy el indexador ya enseña, busca y saca lo de todos los cofres, así que la fase se apoya en él
en vez de poner una segunda red al lado.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Miles de un mismo objeto en un bloque, y ver cuánto queda sin abrirlo.
- Un solo menú para ver, buscar, guardar, sacar y pedir, sobre la red de tuberías de siempre.
- Pedir 64 procesadores y que salgan solos, con sus piezas intermedias, usando las máquinas que ya hay.
- Saber antes de empezar qué va a gastar un pedido y, si se para, por qué.
- Que ni un corte brusco pierda o duplique nada, tampoco a medio pedido.

**No objetivos**
- Una red digital aparte, con sus cables y su controlador.
- Patrones que grabar receta por receta.
- Desbloquear recetas fabricándolas antes: es la fase 7.
- Mantener existencias solas («que siempre haya 500»). Se puede añadir después sobre los pedidos.
- Mejoras que se ponen en un cajón. Para más sitio está el barril.
- Guardar líquidos en discos: para eso están los tanques.
- Bedrock.

**Antiobjetivos** (aunque funcione, sería un fracaso)
- Que un pedido gaste una espada encantada o un objeto con nombre.
- Que una papelera se coma algo que nadie le mandó.
- Que un pedido deje una máquina atascada o le quite el sitio a lo que ya hacía.
- Que una pared de cajones se note en el servidor.

## 3. Restricciones

- Las de la fase 5: SQL solo en su hilo, ninguna tarea por dispositivo, `…utilities.api` solo crece, solo la API pública de Paper 26.1.1 o
  posterior.
- El código va en la base; Storage trae archivos, recetas, textos y arte. **Storage necesita Transport** y la base que salga con ella, que ya
  llevará lo de la 1.2.0. Si falta algo, se apaga con un mensaje claro. Con Machines hay más que pedir, pero no es obligatorio.
- Todo menú lleva su fondo dibujado. Se busca con la caja de texto del indexador (1.1.1), no por el chat.
- Desplegar en main y los precios se preguntan.

## 4. Enfoques considerados

**Cómo encaja con el indexador** (elegido por Sack el 2026-12-28)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **Una sola red (elegido)** | Cajones y discos se unen con tuberías; la terminal es un indexador que además guarda y pide | Storage necesita Transport |
| Red digital aparte | Controlador, cables e importadores propios | Dos sistemas parecidos y seis piezas repetidas |

**Hasta dónde llega un pedido** (elegido por Sack el 2026-12-28)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **Mesas y máquinas (elegido)** | Reparte el trabajo entre las máquinas unidas | Seguir cada pedido, también tras un apagado |
| Solo mesas | Los polvos, placas y aleaciones tienen que estar hechos | Se queda a medias en casi todo lo de Utilities |

**Cómo sabe fabricar** (elegido por Sack el 2026-12-28)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **Sabe sola (elegido)** | Mira qué máquinas tiene unidas y usa el registro de recetas | Puede elegir un camino que no querías: siempre se confirma el plan |
| Un patrón por receta | Control total | Mucho trabajo repetido; si falta uno, el pedido se para |
| Sola, pero se desbloquea | Da progreso | Se cruza con la fase 7 |

**Dónde está lo de un pedido mientras se hace** (decisión mía)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **Dentro del procesador (elegido)** | Al empezar, los materiales pasan a él. Dos pedidos no pueden contar con lo mismo, y procesador y máquinas se guardan en la misma transacción |
| Apartado, pero en su cofre | Un jugador lo saca a mano y el pedido se queda sin él; habría que vigilar cada cofre |

## 5. Las piezas

### 6A

| Id | Nivel | Qué es |
|---|---|---|
| `chest_iron`, `chest_gold`, `chest_diamond`, `chest_advanced` | T1, T2, T3, T4 | Cofres de 90, 135, 180 y 270 huecos en un bloque |
| `drawer_single` — Cajón | T1 | 2 048 de un objeto |
| `drawer_multi` — Cajón de cuatro | T2 | Cuatro objetos, 1 024 de cada uno |
| `drawer_compacting` — Cajón compactador | T2 | Un material en todas sus formas: metes pepitas y sacas lingotes o bloques. Caben 1 024 de la forma mayor |
| `barrel_mass` — Barril masivo | T3 | 65 536 de un objeto |
| `drawer_controller` — Controlador de cajones | T2 | Une una pared de cajones y barriles pegados: los ve la red entera, y un clic guarda todo lo que llevas y ya tiene cajón |
| `tank_xp` — Tanque de experiencia | T2 | Guarda la tuya y te la devuelve, por niveles |
| `trash_item`, `trash_fluid`, `trash_energy` — Papeleras | T1 | Borran lo que les marques |

### 6B

| Id | Nivel | Qué es |
|---|---|---|
| `disk_drive` — Unidad de discos | T3 | Ocho discos. Gasta energía |
| `disk_1k` … `disk_16m` | T3 a T5 | Los ocho del catálogo, con los tamaños de `BALANCE.md` |
| `terminal_storage` — Terminal | T4 | Ver, buscar, sacar, guardar y pedir |
| `terminal_wireless` — Terminal inalámbrica | T4 | La misma, en la mano |
| `range_transmitter` — Transmisor de alcance | T4 | Da a la inalámbrica 64 bloques alrededor |
| `storage_monitor` — Monitor | T3 | Enseña en su frente cuánto queda de un objeto en la red y da señal por encima o por debajo de una cantidad |

### 6C

| Id | Nivel | Qué es |
|---|---|---|
| `crafting_processor` — Procesador de fabricación | T4 | Lleva un pedido. Con tres puestos, tres pedidos a la vez |

### Lo que sale del catálogo

| Id | Por qué |
|---|---|
| `digital_controller`, `network_connector` | La red es la de tuberías |
| `importer`, `exporter` | Son el extractor y el insertador |
| `storage_interface`, `external_storage` | Un cofre se une tocándolo con una tubería |
| `terminal_pattern` | La red ya sabe las recetas |
| `terminal_crafting` | Se pide desde la terminal |
| `storage_security` | Va en el acceso de la terminal: quién mira, guarda, saca y pide |
| `chest_copper` | El juego ya tiene un cofre de cobre |
| `chest_obsidian` | Solo aportaba aguantar explosiones, y todas las piezas de Utilities las aguantan |

`tank_fluid` ya existe desde la 4B.

## 6. La 6A al detalle

**Cofres mejorados.** Un bloque, sin pareja. El menú lleva páginas de 45 huecos y tres botones: buscar, ordenar y guardar lo que ya haya dentro. Se
usa como un cofre: arrastrar, Mayús y clic, varios jugadores a la vez. Con un cofre de más nivel en la mano y agachado, un clic en uno puesto lo
sustituye: lo de dentro pasa al nuevo y el viejo vuelve a la mano. Al romperlo se lleva su contenido, como cualquier pieza de Utilities.

**Cajones y barril.**
```
┌───────────┐   clic derecho         guarda lo de la mano
│   [⛏]    │   doble clic derecho   guarda todo lo que lleves de eso
│  1 240    │   clic izquierdo       saca una pila
└───────────┘   agachado, izq.       saca uno
```
- El frente enseña el objeto y la cantidad. Golpear el frente saca; para romperlo se golpea otro lado, y así nadie lo rompe sin querer. En una
  pared solo queda libre el frente: para eso su menú tiene el botón **Recoger**.
- Agachado y con la mano vacía, el clic derecho abre su menú: **bloqueado** (sigue siendo de ese objeto aunque se vacíe), **tirar lo que sobre**
  (apagado de fábrica), la prioridad, el acceso y Recoger.
- Vacío y sin bloquear, acepta lo primero que se le meta a mano. Por tubería, no: así un objeto suelto no se queda con un cajón.
- Admiten cualquier objeto que se apile. Lo que no se apila, y las shulkers, a los cofres. Dos objetos son el mismo si coinciden en todo, con
  nombre y encantamientos.
- El compactador lee las recetas del juego y de Utilities que van y vuelven sin pérdida (nueve lingotes, un bloque, y al revés). Cuenta en la forma
  más pequeña y enseña hasta tres.
- El controlador alcanza los cajones y barriles unidos entre sí a 16 bloques o menos, hasta 128, del mismo dueño o con confianza. La red los ve con
  una sola tubería tocando el controlador.

**Tanque de experiencia.** Se une a los conductos de experiencia y al universal. En su menú, un clic deja o coge un nivel, y con Mayús, todos.

**Papeleras.** Por tubería o conducto solo aceptan **lo que se les marca**, y solo cuando no cabe en otro sitio. Sin marcas no aceptan nada. La de
objetos admite también cosas a mano: se quedan a la vista hasta pulsar «Borrar», así que un error se deshace. La de energía gasta lo que sobra al
llenarse las baterías, y viene apagada. Lo borrado queda en la auditoría.

**En la red.** Cofres mejorados, cajones, barriles y controladores salen en el indexador desde el primer día, cargados o lejanos. A diferencia
de un cofre del juego, reciben por tubería sin insertador: son piezas nuestras, como una máquina. Vienen con prioridad baja, que se cambia en su
menú: primero comen las máquinas y luego se guarda lo que sobra. A igual prioridad, un objeto va antes al cajón que ya lo tiene. Un extractor
pegado a ellos los vacía como a un cofre.

## 7. La 6B a grandes rasgos

**Discos.** Un objeto gasta un byte por cada ocho unidades y ocho por ser distinto, con 63 distintos como mucho por disco, como dice `BALANCE.md`.
Lo que lleva encantamientos o desgaste cuenta como distinto, así que las herramientas van mejor en cofres. No entran discos con algo dentro ni
objetos con más de 32 KB de datos.

El contenido vive en la base y el disco lleva solo su número. Al sacarlo de la unidad, se va con él. Copiado en creativo, vale el primero que se
use.

Sin energía, la unidad no deja meter ni sacar y su contenido no cuenta para pedidos. No se pierde nada: vuelve con la energía, y los
discos se pueden quitar igual. En la unidad se
elige su prioridad y, si se quiere, qué objetos admite.

**La terminal** es el menú del indexador con tres cosas más:
- **Guardar:** clic en algo de tu inventario, o un botón para guardar todo menos la barra. Va al cajón que ya lo tiene, luego al disco que ya lo
  tiene, a otro disco, al cofre que ya lo tiene y, por último, a cualquiera con sitio. Lo que no cabe se queda contigo.
- **Pedir:** los objetos que se pueden fabricar salen en otra pestaña.
- **Acceso por persona:** mirar, guardar, sacar y pedir, cada uno aparte.

Cada contenedor se comprueba con quien usa el menú, como en el indexador. El indexador sigue igual y a la venta en Transport: es la versión que
solo mira y saca.

**La inalámbrica** se liga a una terminal con un clic. Funciona a 64 bloques de un transmisor de esa red, en el mismo mundo; varios transmisores suman
alcance. Con la red sin cargar dice que está lejos.

## 8. La 6C a grandes rasgos

**Pedir.** En la terminal se elige el objeto y la cantidad, y sale el plan:

```
 64 × Procesador avanzado                    unos 6 min
 Gasta     320 cobre · 128 oro · 64 cuarzo
 Fabrica   128 circuitos (Ensambladora) · 192 placas (Prensa) …
 Falta     12 redstone
 [Empezar]                 [Cambiar receta]      [Cancelar]
```

Si falta algo no empieza, y dice qué. Se puede pedir solo lo que alcanza.

**Cómo elige.** Entre las recetas que puede hacer con lo que hay unido, la que se completa con lo que tienes y, si hay varias, la que gasta menos
pasos y energía. Las que van y vuelven (lingote y bloque) no hacen que dé vueltas. En «Cambiar receta» se marca la preferida para un objeto, o se
prohíbe gastar algo; se recuerda por red. El cálculo tiene tope de tiempo y de pasos: si un pedido es demasiado grande, lo dice.

**Con qué.**
- Recetas del juego: el propio procesador.
- Recetas de las mesas de Utilities: con una mesa puesta en su hueco, las de ese nivel y las de debajo.
- Recetas de máquina: las que estén unidas por tubería con una cara en entrada y otra en salida, y admitan pedidos (un botón suyo, encendido de
  fábrica).
- Las de otros plugins, solo si el servidor añade su nombre en la configuración: pueden tener reglas que no conocemos.
- **Como ingrediente solo vale un objeto normal:** sin nombre, sin encantamientos, sin desgaste y sin contenido.

**Mientras se hace.**
- Al empezar, los materiales pasan al procesador, también los de cofres lejanos. Desde ahí los reparte.
- Un pedido solo usa máquinas vacías, sin otra receta elegida, y las reserva: mientras trabajan para él no reciben nada más por tubería, y lo que hacen vuelve al procesador.
  Al acabar quedan libres. Usa todas las que pueda a la vez.
- Lo que sale «con suerte» no se promete en el plan; si sale, se guarda.
- Los líquidos tienen que llegar a la máquina por sus conductos. Si faltan, el pedido espera y lo dice.
- Con un chunk sin cargar, sin energía o con una máquina rota, se para, dice por qué y sigue solo cuando se arregla. Lo de dentro de una máquina
  rota viaja en su ítem, como siempre: el pedido ofrece cancelar o volver a pedir esa parte.
- Funciona con su dueño desconectado, mientras esté cargado.

**Al acabar** el resultado va al almacén, o a tu inventario si tienes la terminal abierta y lo marcaste. **Al cancelar** vuelve todo lo no gastado.
Lo que no quepa se queda en el procesador, para sacarlo a mano. Romper el procesador se lleva el pedido dentro.

## 9. Que no se pierda ni se duplique

- Cofres mejorados, cajones, barriles, discos, procesadores y máquinas se guardan todos en nuestra base. Lo que pasa de uno a otro está entero en un
  lado o en el otro, en la misma transacción.
- Con los cofres del juego y los muebles sigue valiendo la cuenta de la 5A.
- Entre un jugador y una de estas piezas, el riesgo es el del indexador: lo del último segundo.
- Las cantidades pasan de una pila. Van en su tabla, con número y no con ranuras repetidas.

## 10. Quién puede

Como cualquier pieza: su dueño y quien tenga su confianza. Dos piezas se unen si sus dueños se tienen confianza. Un pedido se mira con los permisos
de quien lo pide, también el nivel de las recetas. Guardar, sacar, borrar y pedir quedan en la auditoría.

## 11. Cambios en la base

**6A**
- `BlockFile`: los tipos `chest`, `drawer`, `barrel`, `drawer_controller`, `tank_xp` y `trash`.
- Una tabla de cantidades por dispositivo y compartimento, en una migración que solo añade.
- `NetChests` y `StockReader`: contar y sacar de piezas nuestras, no solo de contenedores del mundo. Lo mismo con los lejanos.
- `Pipes` y `ItemPusher`: prioridad de una pieza que guarda, el cajón que ya lo tiene primero, y la papelera al final.
- El objeto y la cifra del frente: entidades que solo ve quien está cerca, y que cambian como mucho dos veces por segundo.
- Distinguir frente y lados al golpear.
- Visor de recetas, medidor y `/rpgu admin network inspect` con las piezas nuevas.

**6B:** tablas de discos, los ítems con número y su vínculo, guardar repartiendo por contenedores y los permisos por persona.

**6C:** el que calcula el plan, sobre una copia y fuera del hilo principal; las máquinas reservadas; y la tabla de pedidos.

## 12. Arte

Con la skill minecraft-models. En la 6A: cuatro cofres que se distinguen de lejos, tres cajones, barril, controlador, tanque y tres papeleras, y los
fondos de cofre, cajón, tanque y papelera. En la 6B: la unidad con sus discos a la vista y encendida, los ocho discos, las dos terminales,
el transmisor y el monitor, con los menús de unidad, terminal y monitor. En la 6C: el procesador parado, trabajando y detenido, con los menús del plan y de los pedidos.

## 13. Pruebas de la 6A

- **Unitarias:** cada clic del cajón; bloqueado, lleno y tirando lo que sobra; objetos iguales y casi iguales; el compactador con restos y con
  recetas que pierden; el alcance del controlador; páginas, orden y búsqueda del cofre; sustituir un cofre lleno; papelera sin marcas; prioridad por tubería.
- **Banco con bots:** mina, máquinas y pared de cajones sin tocar nada; dos jugadores en el mismo cofre y en el mismo cajón; 100 000 objetos
  entrando y saliendo, contados; veinte `docker kill` moviendo entre cofres del juego, cajones y máquinas; lejanos desde el indexador; piezas de otro dueño; actualizar desde
  la versión a la venta sin cambiar nada.
- **Rendimiento:** 500 cajones a la vista con 100 cambiando sin parar: menos de 2 ms más por tick. Quietos, menos de 1: en la
  5A, enseñar 1 100 modelos ya costaba 0,6. El indexador con 512
  contenedores, la mitad cajones, dentro de lo que ya cumple.
- **Cliente 26.3 en Paper 26.1.2, como en main:** el frente de los cajones de día, de noche y de lado, los clics, y todos los menús.

Los criterios de la fase entera son los de `PROJECT_PLAN.md`: 64 procesadores avanzados resueltos solos, dos pedidos que no gastan lo mismo, un ciclo
detectado y discos que conservan los objetos exactos.

## 14. Decisiones

**De Sack (2026-12-28):** una sola red con el indexador; los pedidos usan también las máquinas; la red sabe fabricar sola.

**Mías, que Sack puede cambiar al aprobar:**
1. Tres partes, y a la venta con las tres.
2. Salen del catálogo once piezas repetidas o sin sentido hoy (sección 5).
3. Cajón de 2 048, de cuatro de 1 024 cada uno y barril de 65 536. Cofres de 90, 135, 180 y 270.
4. El frente de un cajón saca y nunca lo rompe.
5. Un cajón vacío no se estrena por tubería.
6. La papelera no borra nada que no se le marque.
7. Cofres y cajones reciben por tubería sin insertador, después que las máquinas.
8. Los discos piden energía; los almacenes físicos, no.
9. Un procesador, un pedido.
10. Un pedido solo usa máquinas vacías y las reserva hasta acabar.
11. Solo gasta objetos normales, nunca encantados ni con nombre.
12. La inalámbrica no cruza de mundo.

## 15. Tamaño y orden

Tres proyectos. La 6A es del tamaño de la 5B, la 6B algo mayor y la 6C la más grande y la más arriesgada.

Plan de la 6A:
1. Cantidades grandes: tabla, guardado y cortes en el banco.
2. Cajón y barril, con su frente y sus clics.
3. En la red: tuberías, indexador y lejanos.
4. Cajón de cuatro, compactador y controlador.
5. Cofres mejorados y su sustitución.
6. Tanque de experiencia y papeleras.
7. Arte, menús, recetas, banco completo, cliente y documentos.

No se publica ni se despliega al acabar la 6A ni la 6B.

## 16. Lo que se deja al constructor

- Recetas y consumo de energía, dentro de `BALANCE.md`.
- Cómo se dibuja la cifra del frente y desde qué distancia se ve, midiéndolo.
- Cuántas fabricaciones por segundo hace el procesador.
- Nombres de clases y sitio exacto de cada botón.
