# RPGRoll Utilities, fase 6C: pedidos — diseño (2026-12-29)

Pendiente de que lo apruebe Sack. Concreta la sección 8 de `2026-12-28-utilities-fase6-almacenamiento-design.md`. Lo que aquí no se dice sigue como allí
y como quedaron la 6A y la 6B. Hay **cinco cambios sobre lo aprobado**, en la sección 14.

## 1. Intención

Pedir algo que no tienes y que la fábrica lo haga: ver antes qué gasta, decir que sí y encontrarlo hecho, con todas sus piezas intermedias. Es lo que
cierra Storage y lo que falta para ponerlo a la venta.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- 64 procesadores avanzados con un clic y una cantidad, usando las mesas y las máquinas que ya hay.
- Que gaste lo menos posible de lo que cuesta conseguir.
- Que un pedido no espere para siempre a una máquina que nunca descansa.
- Saber en todo momento qué hace, qué le falta y cuánto queda.
- Que un corte de luz a medio pedido no pierda ni duplique nada.

**No objetivos**
- Mantener existencias solas («que siempre haya 500»).
- Patrones, y desbloquear recetas (fase 7).
- Cola de pedidos: con todos los procesadores ocupados, se dice y no se apunta.
- Traer líquidos: llegan a la máquina por sus conductos, como siempre.
- Usar el fabricador, el encantador, el reparador y las demás máquinas que no trabajan con recetas nuestras.
- Hornos, mesas y cofres del juego como sitio donde fabricar. Bedrock.

**Antiobjetivos**
- Que gaste una espada encantada, un objeto con nombre o algo que le prohibiste.
- Que una máquina se quede reservada, sin trabajar y sin que nadie sepa por qué.
- Que calcular un pedido enorme pare el servidor.
- Que empiece algo que no puede acabar con lo que hay.

## 3. Restricciones

Las de la fase 6, sección 3. Además:
- Mientras no se venda la 1.2.0 de la base, la 6C va en ella y en Storage 1.0.0; si sale antes, en la siguiente.
- Sin Machines instalado hay pedidos igual, con el juego y las mesas.
- No cambia nada de una máquina que no trabaja para un pedido.

## 4. Enfoques considerados

**Qué hace un pedido con una máquina siempre ocupada** (elegido por Sack el 2026-12-29)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **Pide turno (elegido)** | Deja de recibir, acaba lo suyo, trabaja para el pedido y vuelve | Lo que la alimentaba espera un rato |
| Solo las libres | Nunca interrumpe | Una trituradora con la mina enchufada no se vacía nunca, y el pedido no acabaría |

**Qué camino prefiere** (elegido por Sack el 2026-12-29)

| Enfoque | 64 procesadores avanzados | Qué cuesta |
|---|---|---|
| **Menos materiales (elegido)** | 96 diamantes, con máquinas | Más tiempo y energía |
| Lo más rápido | 256 diamantes, en mesas | Lo que decía el diseño de la fase |

**Cómo llegan las piezas a la máquina** (decisión mía)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **El procesador las pone y las recoge él (elegido)** | La tubería solo dice qué está unido. Lo que se mueve va en una transacción, no se mezcla con lo que ya circula y no puede acabar en otra máquina |
| Mandarlas por la red de tuberías | Se verían pasar, pero un nodo, un filtro o un insertador podrían desviarlas, y el pedido no sabría dónde están |

**Cómo se calcula el plan** (decisión mía)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **De arriba abajo, eligiendo en cada pieza el camino más barato, con vuelta atrás si algo no alcanza (elegido)** | Rápido y fácil de explicar. Puede no dar con el mínimo exacto en casos raros, y siempre se ve antes de empezar |
| Buscar el mínimo exacto | Con miles de recetas puede tardar minutos |

## 5. El procesador

Un bloque T4 con dos conexiones: tubería de objetos y cable de energía. Lleva **un pedido**; con tres puestos, tres a la vez.

- **Hueco para una mesa.** Con una mesa de Utilities dentro hace las recetas de su nivel y las de debajo. Sin mesa, solo las del juego. No se puede quitar
  con un pedido en marcha.
- **Lo que hace él:** recetas de mesa de crafteo del juego y de las mesas de Utilities, diez por segundo. Cada una del juego gasta 50 RE; las otras, lo
  que ya gastan en su mesa. Los cubos y botellas que sobran vuelven con lo demás.
- **Su menú** enseña el pedido: qué se hace, por dónde va cada parte, en qué máquinas, qué falta y cuánto queda. Desde ahí se cancela, y se saca a
  mano lo que se quedó dentro. Sin pedido, enseña su mesa y su energía.
- Al romperlo, el pedido viaja en su ítem y sigue al volver a ponerlo en una red que pueda acabarlo. Las máquinas que tenía quedan libres.

## 6. Pedir

En la terminal, un botón nuevo cambia entre **lo que hay** y **lo que se puede pedir**: todo lo que saben hacer el procesador y las máquinas unidas, con el mismo
buscador. También desde la inalámbrica. Cada cosa dice cuánto hay ya.

1. Clic en un objeto y se escribe la cantidad, hasta 10 000 (`orders.max-amount`).
2. Sale el **plan**, con un icono por cosa: lo que gasta y cuánto queda después, lo que fabrica y dónde, lo que falta, lo que sobra, el tiempo y la
   energía aproximados, y las máquinas a las que pedirá turno.
3. **Empezar**, solo si no falta nada. Si falta, **Pedir lo que alcanza** baja la cantidad hasta donde se puede.
4. Clic en algo que fabrica abre **otras maneras** de hacerlo; la elegida queda como preferida. Clic derecho en algo que gasta: **no gastar esto**. Las
   dos cosas se recuerdan en esa terminal, y un botón las borra.
5. Una casilla decide si el resultado viene **a tu inventario** (con la terminal abierta y permiso de sacar) o va al almacén.

Antes de empezar se vuelve a mirar todo: si algo cambió, sale el plan nuevo en vez de empezar con el viejo. Se elige el primer procesador libre que pueda hacerlo.

**Ver los pedidos.** Otro botón de la terminal enseña los procesadores de la red y su pedido. Al acabar, si quien lo pidió está conectado, recibe un aviso.

**Permiso.** La lista de personas de la terminal gana un cuarto botón, **pedir**. Quien tiene confianza y no está en la lista, puede. Los que ya estaban
en la lista empiezan sin él. Las recetas prohibidas a quien pide no entran en su plan. Un pedido lo cancela quien lo hizo o quien puede usar el procesador.

## 7. Cómo elige

- **Qué cuenta.** Lo que esa persona podría sacar por la terminal, más lo lejano si es su dueña. Solo **objetos normales**: sin nombre,
  encantamientos, desgaste ni contenido. Una unidad de discos sin energía no cuenta.
- **Primero lo que ya está hecho.** Si hay 40 circuitos guardados, los usa y fabrica el resto. Si no quieres, «no gastar esto».
- **Entre varias maneras, la que gasta menos.** Cada material pesa según qué parte de lo que tienes se lleva: gastar 200 de 300 diamantes pesa más que
  2 000 de 50 000 de cobre. A igualdad, menos pasos, y luego menos energía. Tu preferida manda siempre que se pueda hacer.
- **Vueltas.** Una pieza no puede necesitarse a sí misma por el camino: lingote y bloque, o lingote y polvo, no dan vueltas.
- **Lo que sale con suerte** no se promete. Si sale, se guarda.
- **Madera, lana y demás recetas que admiten varias cosas:** usa la que más tengas, sin mezclar en una misma pieza.
- **De otros plugins,** solo las de los nombres que el servidor escriba en `orders.recipe-plugins`; viene vacío. Las especiales del juego
  (fuegos, tintes, copiar mapas) no entran.
- **Tope:** el cálculo va fuera del hilo principal, sobre una copia, con dos segundos y 20 000 pasos como mucho. Si no llega, dice que el pedido es demasiado
  grande.

## 8. Las máquinas

**Cuáles valen.** Las de recetas, también las de varios bloques, unidas por tubería a la red del procesador por una cara que no esté cerrada, cargadas, y
con dueños que se tengan confianza. No hace falta marcar una cara de salida: lo hecho lo recoge el procesador.

**Un botón en cada máquina,** «Pedidos», con tres posiciones: **da turno** (de fábrica), **solo libre** y **no**.

**El turno**
1. Está vacía: queda reservada en el momento.
2. Trabaja en lo suyo y da turno: deja de recibir por tuberías y de las máquinas pegadas, acaba lo que lleva y saca lo suyo por donde siempre. Vacía, queda reservada.
3. Reservada, hace **solo la receta del pedido**, tenga lo que tenga elegido su dueño: su elección no se toca y vuelve luego. Nada entra ni sale por
   tubería salvo los líquidos que pide esa receta, y sus huecos no se tocan a mano.
4. En cuanto no le queda trabajo del pedido, vuelve a lo suyo, aunque el pedido siga con otras.

Si después de esperar un minuto no se vacía (le falta un ingrediente, o no tiene dónde sacar), la deja como estaba, prueba con otra y, si no hay, el
pedido dice cuál es y por qué.

**A la vez.** Reparte cada paso entre todas las que valgan, y hace a la vez los pasos que no dependen unos de otros. A cada máquina le da poco trabajo por
delante, para que cancelar devuelva casi todo.

**En la máquina se ve:** su menú dice para quién trabaja, y su dueño puede pulsar **Soltar**: lo de dentro vuelve al procesador y el pedido busca otra. Si
el procesador no está cargado, lo de dentro se queda en ella y el pedido lo da por perdido, como si se hubiera roto.

## 9. Mientras se hace

- **Reunir.** Al empezar, los materiales pasan al procesador, repartidos en varios ticks. Los lejanos se cargan como en el indexador y se
  sueltan al acabar. Si algo no llega (alguien lo sacó antes), devuelve lo reunido y lo dice. Una vez reunido, ya no depende de ningún cofre.
- **Trabajar.** Sigue con la persona desconectada, mientras estén cargados el procesador y las máquinas que usa.
- **Pararse.** Sin energía, con un líquido que no llega, un chunk sin cargar o la salida llena, espera, dice por qué y sigue solo.
- **Algo se pierde.** Si una máquina se rompe con piezas dentro, o se suelta con el procesador sin cargar, el pedido se detiene y ofrece **volver a pedir esa parte**, con su plan, o cancelar.
- **Recetas cambiadas** (`/rpgu reload`): lo que está en una máquina acaba; si un paso que falta ya no existe, el pedido se detiene y ofrece lo mismo.
- **Acabar.** Lo pedido, lo que sobra y lo de la suerte van al almacén por el mismo orden que al guardar en la terminal, o a tu inventario. Lo que no quepa
  se queda en el procesador, que lo intenta cada minuto y no acepta otro pedido hasta vaciarse.
- **Cancelar.** Vuelve al almacén, en el momento, todo lo no gastado y lo ya hecho. También lo que está a medio procesar: una máquina gasta los ingredientes al
  terminar, así que solo se pierde la energía. Lo de una máquina sin cargar vuelve cuando se cargue.

## 10. Que no se pierda ni se duplique

- Todo lo de un pedido está siempre en uno de dos sitios: el procesador o una máquina. Pasar de uno a otro se guarda en una transacción, junto con la reserva y
  el estado del pedido.
- Con los cofres del juego, la cuenta de la 5A. Al dar el resultado a un jugador, el riesgo de siempre: lo del último segundo.
- **Tras un corte,** un pedido que trabajaba sigue por donde iba. Uno que aún reunía devuelve lo reunido.
- Una máquina reservada cuyo pedido ya no existe se libera sola al cargar. Si el procesador está en un chunk sin cargar, la máquina espera; si no tiene
  nada del pedido dentro, a los cinco minutos vuelve a lo suyo.
- Con Storage apagado o sin licencia, los pedidos se paran y las máquinas vuelven a lo suyo. Lo del procesador no se borra.

## 11. Cambios en la base

- Tipo de `blocks/` nuevo: `crafting_processor`.
- Una migración que solo añade: `u_order` (procesador, quién, qué, cuánto, estado, plan, dónde entregar). Lo que guarda va en `u_device_bin`, que ya existe; lo que
  no se apila, en huecos normales, porque una batería lleva su propia carga.
- Un catálogo de recetas para calcular: junta las de mesa, las de máquina y las de mesa de crafteo del juego, que hoy no se leen. Se rehace con `/rpgu reload` y
  `/minecraft:reload`.
- El que calcula el plan, sin nada de Bukkit, para probarlo entero sin servidor.
- `MachineType`: la receta reservada y el dejar de recibir. Con la reserva apagada, el mismo camino de hoy.
- Sacar y guardar en la red sin un jugador delante: hoy `Withdraw`, `Deposit` y `FarFetch` piden uno.
- `TerminalAccess`: el permiso de pedir. Cuentan en el límite de almacenes los procesadores.
- `config.yml`, apartado `orders`: encendido, cantidad máxima, tope de cálculo y plugins admitidos. Es una sección nueva y no toca lo que el servidor ya cambió.
- `/rpgu admin orders`: lista los pedidos, con cancelar. Empezar, acabar y cancelar quedan en la auditoría.

## 12. Arte

El procesador parado, trabajando y detenido. Fondos dibujados de lo que se puede pedir, el plan, otras maneras, los pedidos y el procesador; y el
de personas con su cuarto botón.

## 13. Pruebas

- **Unitarias, sobre todo del plan:** el árbol de 64 procesadores avanzados; el camino que gasta menos; lo ya hecho primero; vueltas; lo que no alcanza y cuánto sí;
  preferida y prohibida; sobras de recetas que dan de dos en dos; líquidos; suerte; el tope. Una prueba al azar con cientos de árboles: lo que gasta
  menos lo que devuelve cuadra siempre. Cada paso del turno.
- **Banco con bots:** 64 procesadores avanzados desde mineral, contados; dos pedidos a la vez con materiales para uno; trituradora con la mina enchufada; tres
  procesadores; cancelar en cada momento; romper procesador y máquina a medias; sin energía, sin líquido, sin sitio; cofres lejanos; persona de la
  lista; espada encantada y lingote con nombre que no se tocan; veinticinco `docker kill` a medio pedido, contando todo; actualizar desde los
  mundos de la 5D, la 6A y la 6B; las pruebas de máquinas de la fase 4 repetidas.
- **Rendimiento:** 8 pedidos a la vez con 64 máquinas: menos de 1 ms más por tick que las mismas máquinas trabajando solas. Procesadores sin pedido: nada
  medible. Calcular 64 procesadores cuánticos con todas las recetas del juego: menos de un segundo, y sin notarse en el tick.
- **Cliente 26.3:** el procesador en sus tres estados y todos los menús.

## 14. Decisiones

**De Sack (2026-12-29):** el pedido pide turno a las máquinas ocupadas; entre varias maneras, la que gasta menos materiales.

**Cambios sobre lo aprobado en la fase 6:**
1. Turno en vez de solo máquinas vacías (Sack).
2. Menos materiales en vez de menos pasos y energía (Sack).
3. A la máquina le basta una cara sin cerrar; antes pedía una de entrada y otra de salida.
4. Una máquina con receta elegida también vale: su elección se aparta y vuelve.
5. Preferidas y prohibidas se recuerdan por terminal, no por red: una red cambia al poner o quitar una tubería.

**Mías, que Sack puede cambiar al aprobar:**
1. «Pedidos» viene en «da turno» en todas las máquinas, también en las ya puestas.
2. Usa lo que ya está hecho antes de fabricar.
3. 10 000 unidades por pedido como mucho.
4. Sin cola: con los procesadores ocupados, no se apunta.
5. Los que ya estaban en la lista de personas empiezan sin permiso de pedir.
6. Un pedido que aún reunía cuando se cortó la luz se cancela y devuelve.
7. Diez fabricaciones por segundo y 50 RE por cada una del juego.

## 15. Orden

1. Catálogo de recetas y el que calcula el plan, con sus pruebas.
2. Procesador, tabla y pedidos solo con el juego y las mesas. Cortes en el banco.
3. Las máquinas: turno, reserva, repartir y recoger. Cortes otra vez.
4. Reunir y devolver sin jugador, también lejanos.
5. Menús: pedir, plan, otras maneras, pedidos, y el permiso.
6. Pararse, perder una parte, cancelar y comandos.
7. Arte, recetas, banco completo, rendimiento, cliente y documentos.

Al acabar va a GitHub. Poner Storage a la venta, su precio y el despliegue se preguntan entonces.

## 16. Lo que se deja al constructor

La receta del procesador, dentro de `BALANCE.md`; nombres de clases; sitio de cada botón; cuánto trabajo se le da por delante a una máquina; y cómo se
guarda el plan en su fila.
