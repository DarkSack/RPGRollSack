# RPGRoll Utilities, fase 5D: el indexador — diseño (2026-12-26)

Pendiente de aprobar. Parte de `2026-12-25-utilities-fase5-transporte-design.md` y de `2026-12-26-utilities-fase5c-enlaces-design.md`; lo que
aquí no se dice sigue como allí.

## 1. Intención

Quien ya tiene la fábrica acaba con decenas de cofres y no recuerda dónde está cada cosa. Sack lo pidió así: «una maquina que podrá revisar todos
los cofres que sean tuyos y buscar el item que quieras y sacarlo directamente de ahi». Después eligió: «por tuberías y verlos y sacarlos y que
tenga buscador».

El indexador es un bloque unido a tus cofres por tuberías. Lo abres, escribes lo que buscas, ves cuánto tienes entre todos y lo sacas con un
clic, también de los cofres lejanos cuya zona no está cargada.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Ver juntos los objetos de todos los cofres unidos al indexador, con su total.
- Encontrar uno escribiendo su nombre en el idioma de quien busca.
- Sacarlo con un clic, esté el cofre cargado o no.
- Que una caída del servidor no pierda nada de lo que se saca.

**No objetivos**
- Guardar objetos desde el menú. Para eso están los insertadores.
- Fabricar desde el menú ni pedir objetos con redstone.
- Mirar dentro de las cajas de shulker: cada una cuenta como un objeto.
- Contar lo que hay dentro de las máquinas, en cofres de ender o en cajas de shulker colocadas.
- Bedrock.

**Antiobjetivos** (aunque funcione, sería un fracaso)
- Que enseñe algo que luego no se puede sacar sin decir por qué.
- Que sirva para vaciar los cofres de otra persona.
- Que abrirlo se note en el servidor, por muchos cofres que haya.

## 3. Enfoques considerados

**Qué cofres entran** (elegido por Sack el 2026-12-26)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **Los unidos por tuberías (elegido)** | La red del indexador decide | Hay que tender tuberías |
| Todos los que colocaste | Se apunta quién coloca cada cofre | No pide tuberías, pero los cofres viejos se añaden uno a uno |

**Los que no están cargados** (elegido por Sack el 2026-12-26)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **Verlos y sacar (elegido)** | Se recuerda lo último que tenían; al sacar se carga el camino un momento | Guardar ese contenido y cargar chunks unos segundos |
| Solo los cargados | Lo que se puede leer ahora | Un cofre lejano no sale y parece que falta |

**Cómo se une un cofre** (decisión mía)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **Basta con que una tubería lo toque (elegido)** | Una fila de cofres se une pasando una tubería por delante |
| Una pieza por cofre | Más control, pero treinta cofres piden treinta piezas y gastan el límite de extremos |

## 4. La pieza

| Id | Nivel | Qué hace |
|---|---|---|
| `indexer` — Indexador | T4 | Enseña lo que hay en los cofres de su red y lo saca |

```
[cofre][cofre][cofre]      [cofre]◀Extractor
══════════════════════════════╪══════ Indexador
```

No gasta energía, como el resto de Transport: su precio es la receta. Se une a tuberías y conductos universales por las seis caras. Cuenta en el
límite de extractores e insertadores. Puede haber varios en una red. No es destino de nada: los extractores no le envían objetos.

## 5. Qué cofres cuentan

- Un cofre, cofre trampa, cofre de cobre o barril **pegado a una tubería, un conducto universal o un interruptor abierto** de la red.
- El que tiene delante un extractor, un insertador o un nodo de la red.
- Los que están al otro lado de un puente o de un enlace, **si sus objetos podrían llegar por él hasta el indexador**: mandan su sentido, su
  botón de objetos, sus marcas y su señal. Lo que un enlace no deja pasar no sale en el menú.

Uno doble cuenta una vez. Los cerrados con llave y los de botín sin abrir no cuentan, como en la 5A.

La tubería saca un brazo hacia el cofre que toca, para que se vea que está unido. Tocarlo no le saca nada: solo un extractor o un nodo lo vacían solos.

## 6. El menú

```
 Indexador                                 34 cofres
 [hierro 1 240] [piedra 8 912] [roble 640] …
 …                 45 huecos, de más a menos cantidad
 [<]   [cofres]      [buscar]      [orden]        [>]
```

- **Clic:** una pila. **Clic derecho:** uno. **Mayús y clic:** todo lo que quepa. Lo que no cabe se queda en su cofre.
- Al pasar el ratón: el total, en cuántos cofres está y cuánto de eso está lejos.
- **Buscar:** se escribe en el chat, como en el visor de recetas. Vale parte del nombre, sin tildes ni mayúsculas, y también el nombre puesto en un
  yunque y el id. Clic derecho quita la búsqueda.
- **Orden:** por cantidad o por nombre.
- **Cofres:** cuántos hay, cuántos no están cargados y, solo al dueño, dónde están.

Se saca primero de los cofres cargados y, entre ellos, del que menos tenga de eso, para ir dejando cofres libres.

**El nombre en su idioma.** El servidor solo conoce los nombres del juego en inglés: «hierro» no encontraría un lingote. La primera vez, el plugin
baja de Mojang los nombres en español y portugués de su versión y los guarda en su carpeta. No envía nada. Sin internet, o con
`indexer.download-names: false`, se busca por el nombre en inglés y por el id. El visor de recetas y las mesas usan la misma búsqueda y mejoran a la vez.

## 7. Los cofres lejanos

**Qué se recuerda.** De cada cofre de una red con indexador: lo que tenía y por qué chunks se llega. Se apunta al descargarse su chunk y al
apagar el servidor, así que también cuenta lo que alguien cambió con el indexador lejos. Lo lejano sale en el menú con una marca y la hora
en que se vio.

**Sacar de uno.** Se usa solo si con los cargados no basta:
1. Se cargan los chunks del camino, sin parar el servidor, y el menú dice «trayendo».
2. Con las tuberías ya activas se comprueba que sigue unido, que se puede tocar y qué tiene de verdad.
3. Se saca, se pone al día lo recordado y se sueltan los chunks.

Si tarda más de 10 segundos, el camino pasa de 64 chunks o el mundo no existe, no se saca nada y se dice por qué. Si ya no está unido, desaparece
de la lista. Una petición a la vez por jugador y cuatro en todo el servidor.

Esos segundos, lo que haya en esos chunks funciona como si alguien pasara por allí. No es un cargador de chunks: el indexador no
mantiene nada cargado, y los enlaces de la 5C se siguen parando.

## 8. Quién puede

- Abrirlo: su dueño y quien tenga su confianza, como cualquier máquina.
- **Cada cofre se comprueba con quien está usando el menú, no con el dueño:** solo ve y saca de los que podría romper según las protecciones. Dar
  confianza en una máquina no abre un cofre protegido.
- De los lejanos no se puede preguntar a las protecciones, así que solo los ve el dueño del indexador, y al sacar se comprueba.
- Las piezas de otro dueño se unen a la red con la regla de siempre: los dos tienen que tenerse confianza.
- Cada retirada queda en la auditoría: quién, qué, cuánto y de qué cofre.

En un servidor sin protecciones, quien ponga una tubería junto a un cofre ajeno puede leerlo, igual que hoy con un extractor o una tolva.

## 9. Que no se pierda ni se duplique

El cofre lo guarda el mundo y el inventario, el archivo del jugador. Lo que sale se apunta en la cuenta del cofre de la 5A, y el jugador se guarda
en el mismo segundo. Una caída en ese segundo puede devolver lo último sacado al cofre y dejarlo también en el jugador, o al revés; antes
o después de él, no. Es menos riesgo que el de sacar a mano de un cofre, donde pueden pasar minutos.

Antes de soltar los chunks de un cofre lejano se espera a que las dos cosas estén guardadas.

## 10. Cambios en la base

- `BlockFile`: el tipo `indexer`.
- Los cofres de una red, con los que se llega contra el sentido de los pasos. `Hangers.sources` ya hace ese recorrido entre redes.
- `Pipes.arm`: el brazo hacia un cofre, que se rehace al poner o romper uno al lado.
- `ChestStore`: sacar un objeto de un cofre entero, no de una ranura.
- Dos tablas nuevas, en una migración que solo añade: lo recordado de cada cofre, y qué cofres ve cada indexador y por dónde. Se borran al
  romper el indexador.
- Nombres del juego por idioma, para las tres búsquedas.
- `config.yml` de la base: `indexer.max-chests: 512` y `indexer.download-names: true`. Pasado el máximo entran los más cercanos y el menú lo dice.
- Medidor, `/rpgu admin network inspect` y visor de recetas, con la pieza nueva.

Sin Transport nada de esto actúa, salvo la búsqueda por idioma.

## 11. Arte

Con la skill minecraft-models: el indexador, parado y con el menú abierto por alguien, reconocible por todos sus lados y de noche; y el brazo
de la tubería contra un cofre. Un fondo de menú dibujado.

## 12. Pruebas

- **Unitarias:** qué cofres cuentan (pegado, por extremo, doble, con llave, por puente y enlace en los dos sentidos, con marcas); suma y orden; búsqueda con
  tildes, por id y por idioma; sacar una pila, uno y todo, con el inventario casi lleno; cofre vaciado o cortado entre dibujar y hacer clic; permisos de
  quien usa el menú; lo recordado al descargar; camino largo, sin mundo y tarde.
- **Banco con bots:** 40 cofres unidos, buscar y sacar; un cofre en el Nether por un enlace, sin nadie allí; dos jugadores sacando lo mismo a la vez;
  alguien de confianza que no ve lo protegido ni lo lejano; veinte `docker kill` sacando de cofres cargados y lejanos, contando
  todos los objetos; actualizar desde la 1.0.0 y desde un mundo de la 5C.
- **Rendimiento:** 512 cofres dobles llenos. Abrir o buscar no sube ningún tick más de 5 ms. Con el menú cerrado, lo nuestro no pasa de 0,1 ms.
  Descargar un chunk con 20 cofres recordados, 2 ms.
- **Cliente 26.3:** el modelo, los brazos hacia los cofres, el menú y buscar «hierro» en español.

## 13. Decisiones

**De Sack (2026-12-26):** los cofres son los unidos por tuberías, se ven y se saca de los lejanos, y tiene buscador.

**Mías, que Sack puede cambiar al aprobar:**
1. Basta con que una tubería toque el cofre; no hace falta una pieza por cofre.
2. Solo saca, no guarda.
3. Cada cofre se comprueba con quien usa el menú, y los lejanos solo los ve el dueño del indexador.
4. Para sacar de uno lejano se carga su camino unos segundos.
5. Los nombres en español y portugués se bajan de Mojang una vez; se puede apagar.
6. No gasta energía. Es de nivel 4.
7. Hasta 512 cofres por indexador.

## 14. Tamaño y orden

Es un proyecto, menor que la 5C. Un solo plan:
1. Los cofres de una red y el brazo de la tubería.
2. Sumar, ordenar y buscar, con los nombres por idioma.
3. El menú y sacar de los cargados.
4. Recordar los lejanos y sacar de ellos.
5. Medidor, arte, receta, banco completo, cliente y documentos.

Con esto Transport queda completo. Ponerlo a la venta es otro paso: precio y despliegue en producción los decide Sack.

## 15. Lo que se deja al constructor

- La receta, dentro de `BALANCE.md`, con piezas de nivel 4.
- Nombres de clases y sitio exacto de cada botón.
- Cómo se reparte la lectura de los cofres entre ticks para cumplir los tiempos.
