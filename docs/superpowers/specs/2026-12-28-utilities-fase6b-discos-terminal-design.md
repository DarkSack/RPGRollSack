# RPGRoll Utilities, fase 6B: discos y terminal — diseño (2026-12-28)

Pendiente de aprobar por Sack. Concreta la sección 7 de `2026-12-28-utilities-fase6-almacenamiento-design.md`. Lo que aquí no se dice sigue como allí
y como quedó la 6A. Hay **un cambio sobre lo aprobado**: el acceso por persona (sección 6).

## 1. Intención

La 6A guarda mucho de pocas cosas. La 6B guarda un poco de todo en un solo bloque y deja usar la sala entera desde un menú, o desde la mano, sin
acordarse de qué hay en cada cofre.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Cientos de objetos distintos en un bloque, sin perder ni un dato de ninguno.
- Vaciar el inventario en la red con un clic, y que cada cosa vaya a su sitio.
- Usar la red a distancia, dentro de un alcance que se construye.
- Dejar que alguien guarde sin poder sacar.
- Ver cuánto queda de algo sin abrir nada, y que la redstone reaccione.

**No objetivos**
- Pedir fabricaciones: es la 6C. La pestaña, el botón y el permiso de «pedir» salen con ella.
- Repartir los discos de una unidad por prioridades distintas: la prioridad es de la unidad.
- Recargar la inalámbrica, o que gaste energía.
- Discos de líquidos, y Bedrock.

**Antiobjetivos**
- Que un disco copiado duplique lo de dentro.
- Que un disco lleno desaparezca sin que nadie pueda devolverlo.
- Que un permiso de la terminal abra algo que no es de su dueño.

## 3. Restricciones

Las de la fase 6, sección 3. Además: mientras no se venda la 1.2.0 de la base, la 6B va en ella y en Storage 1.0.0; si sale antes, en la siguiente.

## 4. Enfoques considerados

**Dónde vive lo de un disco**

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **En la base, y el disco lleva un número (elegido, ya en el diseño de la fase)** | El ítem pesa lo mismo vacío que lleno | Hay que impedir que dos copias valgan, y poder rescatar |
| Dentro del ítem | Nada que rescatar | Un ítem de megas puede echar a un jugador del servidor, y copiarlo duplica |

**Qué pasa si se destruye el ítem** (elegido por Sack el 2026-12-28)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **Casi indestructible (elegido)** | Aguanta todo menos el vacío, y hay rescate de 30 días | Una regla y un comando más |
| Se pierde, con rescate | Hay riesgo al transportarlo | Más avisos a los admins |
| Se pierde del todo | Sin rescate | Un despiste borra meses |

**Cómo se guarda por la terminal**

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **El menú reparte por contenedores (elegido, ya en el diseño)** | Lo mismo que saca, al revés | Un orden que explicar |
| Meterlo en la red de tuberías | Reusa el reparto | Acabaría en máquinas y papeleras |

## 5. Unidad y discos

**La unidad** tiene ocho huecos, un frente con los discos a la vista y su luz, y dos conexiones: tubería de objetos y cable de energía. Para la red es
una pieza que guarda, como un cajón: recibe sin insertador, el indexador y el extractor la ven, y recibe después que las máquinas.

- **Clic** abre su menú: los ocho discos, bytes y tipos usados, prioridad, filtro y acceso. **Clic con un disco en la mano** lo mete en el primer
  hueco libre.
- **Filtro:** si se marca algo, por tubería y por terminal solo entra eso. Lo que ya estaba dentro se queda y se puede sacar.
- **Vaciar un disco:** Mayús y clic pasa su contenido a los otros discos de la unidad, lo que quepa. Es la forma de cambiarlo por uno mayor.
- **Energía:** 8 RE por tick y 2 más por disco puesto, con reserva propia. Sin energía su luz se apaga, no deja meter ni sacar objetos, no cuenta
  en la red y la terminal avisa de cuántas unidades están así. Los discos se pueden quitar igual.
- **Al romperla,** los discos viajan en su ítem, como lo de una máquina. Ese ítem tiene la misma protección que un disco.

**Qué cabe.** Ocho bytes por cada objeto distinto y uno por cada ocho unidades, redondeado hacia arriba; 63 distintos por disco. Los tamaños, los de
`BALANCE.md`. Al entrar, primero el disco que ya lo tiene y luego el primero con sitio, por orden de hueco. Dos objetos son el mismo si se
apilarían entre sí.

**Qué no entra:** discos con algo dentro, unidades con discos, cajas, sacos y demás objetos con otros dentro, y los que pesen más de 32 KB.

**Un disco y su número**
- Recién hecho no tiene número y sirve en recetas. Lo recibe al guardar lo primero, y lo pierde si se saca vacío.
- El número lleva una vuelta: cada vez que el disco sale de una unidad la base la sube, y el ítem lleva la nueva. Solo entra el ítem con la vuelta de
  la base y que no esté ya puesto en otra unidad. De dos copias vale la primera que se mete; la otra queda muerta, lo dice y se apunta en la auditoría.
- Fuera de la unidad enseña lo que llevaba: bytes, tipos y los cinco objetos con más cantidad.
- La vuelta y quién lo tiene puesto se guardan en la misma transacción que la unidad, y después se guarda al jugador. Si el servidor cae entre medias,
  el disco puede faltarle a los dos: se rescata. Nunca vale dos veces.

**Protección.** En el suelo no se quema, no explota, no desaparece con el tiempo y no lo rompe un cactus. Al vacío sí cae. Si se destruye así, o por
otra vía que veamos, el contenido se marca y se borra a los 30 días (`disks.keep-lost-days`). **Lo que no vimos destruirse no se borra nunca**: puede
estar en un cofre olvidado.

**Rescate.** `/rpgu admin disk list <jugador>` enseña los discos que ese jugador fue el último en tener, si están puestos, fuera o perdidos, y qué llevan.
`/rpgu admin disk restore <número>` da un disco nuevo con ese contenido y mata el anterior. Con uno puesto en una unidad se niega. Los dos piden
confirmación y quedan en la auditoría.

## 6. La terminal

Es el indexador con guardar y con personas. El menú es el mismo: ver, buscar, ordenar, sacar y traer de lejos. El indexador sigue igual en Transport.

**Guardar**
- Clic en algo de tu inventario guarda esa pila; clic derecho, uno.
- Un botón guarda todo menos la barra, la armadura y la otra mano.
- **Adónde va:** antes a las piezas de prioridad más alta. Dentro de la misma: cajón que ya lo tiene, disco que ya lo tiene, otro disco, cofre que
  ya lo tiene, cofre con sitio. Un cajón vacío no se estrena. Nunca a máquinas ni papeleras.
- Solo a lo que está cargado. Lo que no cabe se queda contigo y el menú dice cuánto.

**Personas.** Quien puede abrir una terminal es, como siempre, su dueño, quien tiene su confianza y, si es pública, cualquiera. El menú de
acceso añade una lista de personas, que solo toca el dueño, con tres botones cada una: **mirar, guardar y sacar**. Se añaden escribiendo el nombre
en la caja de texto.
- A alguien de confianza se le puede quitar un permiso aquí. Aviso en el propio botón: sigue pudiendo abrir los cajones a mano; para impedirlo hay que
  quitarle la confianza.
- **Cambio sobre lo aprobado.** El diseño de la fase dice que cada contenedor se comprueba con quien usa el menú. Así, alguien sin confianza
  no vería nada aunque estuviera en la lista, y «guarda pero no saca» no serviría. Propuesta: para quien está en la lista, las piezas de
  Utilities **del mismo dueño que la terminal** obedecen a la lista. Los cofres del juego, los muebles y las piezas de otros se siguen
  comprobando con esa persona. Sin nadie en la lista, nada cambia.
- Guardar y sacar quedan en la auditoría con su nombre.

## 7. La inalámbrica y el transmisor

- El transmisor se une a la red por tubería y no gasta energía. Da 64 bloques alrededor (`range`), medidos en línea recta.
- La inalámbrica se liga con un clic en una terminal que puedas abrir. Clic al aire abre ese menú, con los mismos permisos que delante de ella.
- Vale si estás en el mismo mundo, a su alcance o al de cualquier transmisor cargado de la misma red. Se mira al abrir y cada segundo: al
  salirte se cierra y lo dice.
- Dice por qué no abre: lejos, terminal rota, sin permiso o red sin cargar.

## 8. El monitor

- Clic con un objeto en la mano elige qué mira; también en su menú. En su frente salen el objeto y la cantidad de la red, como en un cajón.
- Señal: apagada, **por encima** o **por debajo** de una cantidad que se escribe. Da redstone de 15 a los bloques que toca, y a los cables de señales.
- Cuenta lo de la red de tuberías que podría sacar su dueño, también lo último visto de lo que no está cargado, para que irse no cambie la señal.
  Los cofres de sitios protegidos cuentan solo si se pudo preguntar por su dueño, como con el extractor.
- Un recuento por red cada 5 segundos, compartido por todos sus monitores y repartido en ticks.

## 9. Que no se pierda ni se duplique

- Disco, unidad y lo que se mueve entre piezas nuestras van en una transacción.
- Con cofres del juego, la cuenta de la 5A. Con un jugador, el riesgo de siempre: lo del último segundo.
- Hasta que la base responde, una unidad recién cargada no recibe ni da, y la terminal dice que está leyendo.
- Si se restaura una copia vieja de la base, los discos con una vuelta mayor no entran: se avisa, y se devuelven con `restore`.
- Con Storage apagado o sin licencia no se borra nada.

## 10. Cambios en la base

- Tipos de `blocks/`: `disk_drive`, `terminal`, `range` y `monitor`. Los bytes de cada disco, en un archivo de Storage que se puede cambiar.
- Una migración que solo añade: `u_disk` (número, tipo, vuelta, unidad donde está, último jugador, perdido el) y `u_disk_item` (disco, objeto, cantidad).
- La unidad cumple `StoreType`, así que tuberías, indexador y lejanos la tratan como un cajón. Solo se vuelve a leer si cambió.
- La sesión del indexador, compartida con la terminal; el menú abierto a distancia mira el alcance y no los bloques al jugador.
- El guardado por contenedores, con vuelta atrás si algo falla a medias.
- `DrawerFronts` sirve también para el monitor.
- La señal del monitor es lo único sin precedente: los bloques de Utilities son barreras y no dan redstone. **Se prueba lo primero.** Si no sale
  limpio, el monitor da señal solo a los cables de señales y se te dice antes de seguir.

Cuentan en el límite de almacenes: unidad, terminal, transmisor y monitor.

## 11. Arte

La unidad con ocho ranuras que enseñan qué discos hay, apagada y encendida; ocho discos que se distinguen por color y marca; terminal, inalámbrica,
transmisor y monitor. Fondos dibujados de unidad, terminal, personas y monitor.

## 12. Pruebas

- **Unitarias:** bytes y tipos en el límite justo; objetos iguales y casi iguales; qué no entra; copias y vueltas; vaciar un disco a medias; el orden al
  guardar; cada permiso con cada tipo de contenedor; alcance; la señal del monitor justo en su cantidad.
- **Banco con bots:** 500 objetos raros (encantados, con nombre, libros, mapas) que entran y salen idénticos; 100 000 unidades contadas; veinte
  `docker kill` metiendo y sacando discos y objetos; copias en creativo; lava, explosión, cactus y vacío; rescate; dos jugadores en la misma terminal;
  persona de la lista contra cajón del dueño, cajón ajeno y cofre protegido; sin energía; lejanos; inalámbrica entrando y saliendo del alcance; actualizar
  desde la versión a la venta.
- **Rendimiento:** 32 unidades llenas (16 128 tipos) en una red de 512 contenedores: menos de 2 ms más por tick con el menú abierto y menos de 0,5
  cerrado. 50 monitores en esa red: menos de 0,5.
- **Cliente 26.3:** todos los menús, la unidad por sus lados, discos en el suelo y en la mano, y el monitor de día y de noche.

## 13. Decisiones

**De Sack:** el disco es casi indestructible, con rescate de 30 días.

**Mías, que Sack puede cambiar al aprobar:**
1. La lista de personas manda sobre las piezas del dueño de la terminal (sección 6). Es el cambio sobre lo aprobado.
2. Lo que no vimos destruirse no se borra nunca, aunque ocupe sitio en la base.
3. Romper la unidad se lleva los discos dentro, no los tira.
4. La unidad gasta 8 RE por tick más 2 por disco. Terminal, inalámbrica, transmisor y monitor no gastan.
5. Un disco vaciado vuelve a ser un disco sin número.
6. Guardar por la terminal no carga chunks lejanos; sacar sí, como ahora.
7. El monitor cuenta también lo último visto de lo no cargado, y se pone al día cada 5 segundos.
8. No se guarda solo lo que lleves: siempre con un clic.

## 14. Orden

1. Prueba de la señal del monitor.
2. Discos: tablas, número y vuelta, unidad, energía y protección. Cortes en el banco.
3. La unidad en la red: tuberías, indexador, lejanos, filtro y vaciar.
4. Terminal: guardar y personas.
5. Inalámbrica y transmisor.
6. Monitor.
7. Rescate, arte, menús, recetas, banco completo, cliente y documentos.

No se publica ni se despliega: Storage sale con la 6C.

## 15. Lo que se deja al constructor

Recetas, dentro de `BALANCE.md`; nombres de clases; sitio de cada botón; y cómo se dibujan los discos en el frente.
