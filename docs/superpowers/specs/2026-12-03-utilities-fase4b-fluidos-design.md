# RPGRoll Utilities, fase 4B: bloques en YAML y fluidos — diseño (2026-12-03)

Parte del diseño general `2026-11-25-rpgroll-utilities-design.md`. Aquí se detalla la 4B; lo que no se dice, sigue como en el
diseño general y en el plan de la 4A.

## 1. Intención

Utilities va a ser el plugin con más contenido de RPGRoll. Sack quiere que **cada bloque sea un archivo YAML**, para que el
dueño del servidor ajuste los que vienen, haga otros nuevos o quite los que no quiera, sin tocar el jar (Sack,
2026-12-03). La 4B lo construye, y encima añade lo que el plan general le reservaba:

- los fluidos (`core_fluids`), virtuales y medidos en mB;
- el tanque y la bomba, que Sack metió en la 4B y puso en la **base** (2026-12-03);
- las ocho máquinas que piden fluidos y las salidas con probabilidad.

Por qué en la base: la base ya trae toda la energía (generadores, cables y acumuladores). Los fluidos siguen el mismo
modelo, y así ninguna expansión futura (Farming, Arcane…) obliga a comprar Machines por un tanque.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Una carpeta de bloques por plugin, con un archivo por bloque. Añadir es copiar un archivo; quitar es borrarlo o poner
  `enabled: false`.
- Las cinco máquinas de la 4A pasan a ese formato. No están publicadas, así que no hace falta migrar datos de nadie.
- Fluidos guardados con la misma garantía que los ítems: una caída no duplica ni pierde líquido entre dos dispositivos.
- Tanque, bomba y ocho máquinas: lavadora, purificadora, extrusora, cristalizadora, refinadora, licuadora, solidificadora
  y destilador.
- Salidas con probabilidad en cualquier receta de máquina.
- Generador de combustión, para que el combustible de la refinadora sirva de algo.

**No objetivos**
- Inventar comportamientos desde YAML. Un archivo crea bloques de un **tipo** que ya existe (máquina de recetas, tanque,
  bomba); un comportamiento nuevo sigue siendo código.
- Pasar a YAML los dispositivos de la base que ya existen (generadores, cables, acumuladores, mesas). Va en una parte
  pequeña después (sección 8).
- Tuberías (fase 5), contenedor portátil y bomba de drenaje (siguen en Storage y Transport), botellas de agua, fluidos
  reales en el mundo y Bedrock.
- La experiencia como fluido (4D).

**Antiobjetivos** (aunque funcione, sería un fracaso)
- Duplicar o perder fluidos o ítems: con una caída, al romper un dispositivo, con la bomba o al cambiar un YAML.
- Que un archivo roto tumbe los demás bloques o el arranque.
- Que una actualización del plugin devuelva un bloque que el dueño borró.
- Que reducir las ranuras o los depósitos de un bloque borre lo que había dentro.
- Que la bomba cambie bloques donde el dueño de la bomba no puede romper.

## 3. Restricciones

- Las de la 4A siguen vigentes: paquete y namespace, `SafeMath` y `long`, nada de SQL en el hilo principal, ninguna tarea
  por dispositivo, textos en los tres idiomas, no tocar `common/`, `recipes/` ni `machines/`, y en `…utilities.api` solo
  se añade.
- Las migraciones solo van hacia delante (diseño general, sección 9, punto 6). La tabla nueva de fluidos es una migración de la base.
- Los mB son `long` con aritmética saturada, como la energía.
- Preguntar a Sack antes de compilar; sin commit, push, tienda ni producción sin su permiso.

## 4. Enfoques considerados

**Cómo se organizan los YAML de los bloques**

| Enfoque | Cómo es | A favor | En contra |
|---|---|---|---|
| **Un archivo por bloque (elegido por Sack)** | Carpeta `blocks/` (o `machines/`) con `crusher.yml`, `ore_washer.yml`… | Añadir y quitar es copiar y borrar; un archivo roto solo afecta a su bloque; es lo que conocen los dueños de servidor (ItemsAdder, Oraxen, MythicMobs) | Un ajuste global obliga a tocar muchos archivos; una actualización podría devolver los borrados |
| Un archivo grande por plugin | Como el `machines.yml` de la 4A | Pocos archivos | Con más de 40 bloques, editarlo rompe con facilidad y un error puede tumbar todo |

Los dos problemas del elegido se resuelven en 5.1: multiplicadores globales en `config.yml` y una lista de copiados que
impide devolver un bloque borrado.

**Cómo se guardan los fluidos** (decisión mía, Sack puede cambiarla)

| Enfoque | Cómo es | Por qué |
|---|---|---|
| **A · Depósitos internos (elegido)** | Cada dispositivo tiene depósitos con fluido y mB, en una tabla propia que se guarda en el mismo lote que los ítems y la energía | Encaja con lo que existe; el paso entre máquinas copia el de los ítems y las tuberías de la fase 5 van encima |
| B · Ítems virtuales | Un «ítem de agua» con los mB en la ranura | Cantidades enormes en una pila, más riesgo de duplicar y apaños para esconderlos |
| C · Redes compartidas | Los tanques conectados reparten un depósito | Solo tiene sentido con tuberías (fase 5) |

## 5. Diseño

### 5.1 Bloques en YAML

**Dónde.** Cada plugin tiene en su carpeta de datos una carpeta `blocks/`: la base, para el tanque y la bomba, y Machines,
para sus máquinas. Se admiten subcarpetas para ordenar. El **id es el nombre del archivo** (`[a-z0-9_]+`), así no puede
haber dos ids distintos en el mismo archivo. Si dos plugins traen el mismo id, gana el primero en cargar y el otro se
omite con el motivo `duplicate`.

**Campos comunes**

| Campo | Qué es | Si falta |
|---|---|---|
| `type` | `machine`, `tank` o `pump` (los tipos que existen) | Error: el bloque se omite |
| `enabled` | `false` lo apaga sin borrar el archivo | `true` |
| `tier` | 1 a 3: búfer y transferencia de ese nivel en `energy.yml` | Error |
| `name` | `{es: …, en: …, pt_BR: …}` | La clave de idioma del plugin; si tampoco hay, el id |
| `model` y `model_on` | `item_model` apagado y encendido | `rpgroll_utilities:<id>` y `<id>_on`; si el paquete no los tiene, el modelo genérico de su tipo |
| `menu` | Fondo del menú: uno de los que trae el paquete | El genérico de su tipo |
| `craft` | Receta en las mesas: `{tier, ingredients}`, formato de `recipes.yml` | El bloque solo sale con `/rpgu give` |

**Campos de `machine`**: `slots: {inputs: 1-6, outputs: 1-6, one_per_ingredient}`, `fluids` (depósitos, ver 5.2),
`ticks`, `energy`, `import` y `recipes`, con las mismas reglas que el `machines.yml` de la 4A más lo de 5.2 y 5.4.

**Los archivos por defecto.** El jar trae los suyos. Al arrancar, se copian los que faltan **y que nunca se copiaron**:
la carpeta guarda una lista `.copied` con los ids ya entregados. Así una actualización trae los bloques nuevos, pero no
devuelve uno que el dueño borró. Para recuperar uno, se quita su línea de `.copied` y se reinicia; está en la cabecera de
cada archivo.

**Ajustes globales.** `config.yml` de cada plugin tiene `blocks.energy-multiplier` y `blocks.time-multiplier` (1.0 por
defecto), para no tener que editar 40 archivos para un cambio general.

**Qué se aplica con `/rpgu reload` y qué pide reiniciar**

- Con `/rpgu reload`: nombres, `ticks`, `energy`, `import`, recetas, `craft`, modelos y fondos. Un modelo o un fondo
  nuevo necesita además que el paquete lo tenga: el dueño pone su textura en su paquete y, con SackResourcePack,
  `srp publish`.
- Al reiniciar: añadir o quitar bloques, `enabled`, `type`, `tier`, las ranuras y los depósitos. Cambiarlos en marcha
  rompería inventarios abiertos y redes de energía. `/rpgu reload` avisa si hay algo de esto pendiente.

**Errores.** Un archivo roto, o un bloque con un campo no válido, se omite entero con su primer motivo en el log y en
`/rpgu blocks validate`. Los demás cargan. Una receta no válida se omite sola, como en la 4A.

**Quitar un bloque con dispositivos colocados.** Se comportan como hoy al quitar la expansión: quietos con su contenido,
sin modelo, y un administrador los recupera con `/rpgu machine recover <id>`. Si el bloque vuelve, vuelven a funcionar.

**Reducir ranuras o depósitos.** Lo que quede fuera **no se borra**: se queda en la base de datos y reaparece si el
tamaño vuelve. El arranque avisa en el log de cuántos dispositivos tienen contenido escondido, y `/rpgu machine recover`
puede darlo. Así cambiar un YAML nunca pierde ítems.

**La API.** `registerMachine` y `MachineSpec` siguen, para máquinas hechas en código. El cargador de YAML usa el mismo
camino. En la API solo se añade: el tipo de bloque (`machine`, `tank`, `pump`) y los depósitos de fluido de una máquina.

**La 4A pasa al formato.** `machines.yml` se parte en cinco archivos de `blocks/` (uno por máquina, con su receta de
fabricación y sus recetas). Las recetas de las mejoras pasan a un `recipes.yml` de Machines. `MachineCatalog.java`
desaparece.

### 5.2 Fluidos

**Registro de fluidos: `fluids.yml` de la base**, también configurable. Cada fluido tiene id, nombre en los tres idiomas,
color (para su icono en los menús), el cubo que lo lleva si existe y el bloque del mundo que es si existe. Los que trae
(decisión mía):

| Id | Cubo | Bloque del mundo | Para qué |
|---|---|---|---|
| `water` | WATER_BUCKET | WATER | Lavadora, destilador, extrusora, cristalizadora |
| `lava` | LAVA_BUCKET | LAVA | Extrusora, generador de lava |
| `distilled_water` | — | — | Purificadora, cristalizadora |
| `crude_oil` | — | — | Refinadora |
| `fuel` | — | — | Generador de combustión |
| `molten_iron`, `molten_gold`, `molten_copper` | — | — | Licuadora y solidificadora |

**Depósitos.** Un bloque declara los suyos: `fluids: [{role: input, capacity: 8000}, {role: output, capacity: 8000}]`.
Cada depósito lleva un solo fluido a la vez y se vacía del todo antes de aceptar otro. Una receta de máquina pide
`fluid_inputs: {water: 1000}` y puede dar `fluid_outputs: {fuel: 500}`. Un depósito de entrada vacío solo acepta un
fluido que pida alguna receta de esa máquina, igual que el filtro de ítems de la 4A. Si hay varios depósitos de entrada,
el líquido va al primero que ya tenga ese fluido y, si no, al primero vacío (decisión del constructor si hace falta afinar).

**Guardado.** Tabla nueva `u_device_fluid(device_id, tank, fluid, amount)`, con migración de la base. Va en el mismo lote
y la misma transacción que los ítems y la energía, así que el paso de líquido entre dos dispositivos tiene la misma
garantía que el de ítems de la 4A. Al romper un dispositivo, su líquido se queda con él en la base, como su inventario.

**Cubos.** Todo bloque con depósitos tiene en su menú una ranura de cubo de entrada y otra de salida. Un cubo lleno se
vacía en un depósito de entrada que admita ese fluido y deja el cubo vacío en la salida. Un cubo vacío se llena con
1 000 mB de un depósito de salida cuyo fluido tenga cubo.

**Paso entre dispositivos pegados.** Las caras de la 4A valen para ítems **y** fluidos: una cara en Salida empuja las dos
cosas al vecino, que las toma por su cara de Entrada (decisión mía, sin un segundo juego de caras hasta que lo pidan las
tuberías). El caudal por empuje sale del nivel, en `energy.yml` junto a la transferencia: T1 250 mB, T2 1 000 mB y T3
4 000 mB. Dueños distintos, como en la 4A: solo si cada uno puede usar el dispositivo del otro.

**Menús.** Cada depósito se ve como un icono del color de su fluido con «Agua: 4 000 / 8 000 mB». Hacer clic en él con un
cubo en el cursor hace lo mismo que la ranura de cubo.

### 5.3 Tanque y bomba (base)

**Tanque** (`type: tank`). Un depósito que recibe por las caras de Entrada y empuja por las de Salida. Tres archivos por
defecto, para enseñar lo que da el formato: `tank_basic` (T1, 16 000 mB), `tank_industrial` (T2, 64 000 mB) y
`tank_advanced` (T3, 256 000 mB). Al romperlo guarda su líquido, como las máquinas.

**Bomba** (`type: pump`). Saca fuentes de fluidos con bloque del mundo (agua y lava) y las mete en su depósito.

- Campos: `radius` (por defecto 8 a los lados y 16 hacia abajo), `interval` (ticks entre fuentes, 20 por defecto),
  `energy` (RE por fuente, 200 por defecto) y `capacity`.
- Busca la fuente más cercana en su zona, la quita y suma 1 000 mB, todo en el hilo principal y en ese orden. El agua
  infinita la rellena el propio juego.
- **Protecciones:** antes de quitar cada fuente pregunta si el dueño de la bomba puede romper ese bloque (el mismo
  servicio de protecciones que usan las máquinas). Si no puede, se salta esa fuente.
- La búsqueda se hace por partes dentro del presupuesto del planificador; nunca recorre toda la zona en un tick. Con el
  depósito lleno, sin energía o sin fuentes, la bomba se duerme hasta que algo cambie.
- Solo con el chunk cargado.

### 5.4 Salidas con probabilidad

Una receta puede llevar salidas extra: `extra: [{item: dust_gold, amount: 1, chance: 0.1}]`. La suerte se tira en el
servidor al acabar cada operación. El control `gain` de la 4A cuenta los fluidos como un recurso más (los mB entran en la cuenta igual que los ítems) y
cuenta **el máximo posible**, no la media, para que ninguna
vuelta pueda dar ganancia ni con suerte. El recetario enseña el porcentaje. El tope de `max_yield_per_raw` (4) de
BALANCE se comprueba también con el máximo.

### 5.5 Las ocho máquinas y el generador

Contenido elegido por mí (Sack me delegó el contenido desde el 2026-10-03). Los números exactos van al plan y a
BALANCE.md, dentro de estas líneas:

| Máquina | Nivel | Qué hace |
|---|---|---|
| Lavadora (`ore_washer`) | T3 | Mineral bruto + 1 000 mB de agua → 2 polvos y un 50 % de un tercero (2,5 de media, como BALANCE) |
| Purificadora (`purifier`) | T3* | Mineral bruto + 1 000 mB de agua destilada → 3 polvos (la ruta de 3 de BALANCE) |
| Destilador (`distiller`) | T2 | Agua → agua destilada |
| Extrusora (`extruder`) | T2 | Con agua y lava dentro (sin gastarlas) hace piedra, adoquín y basalto; la obsidiana gasta 1 000 mB de lava |
| Licuadora (`liquefier`) | T3 | Hielo → agua; bloque de magma → lava; lingote o polvo de hierro, oro o cobre → 100 mB de metal fundido; carbón → crudo |
| Solidificadora (`solidifier`) | T3 | Agua → hielo; 100 mB de metal fundido → lingote; 900 mB → bloque |
| Refinadora (`refinery`) | T3 | Crudo → combustible |
| Cristalizadora (`crystallizer`) | T3 | Agua destilada + polvos → cristales (cuarzo, cristal energético por otra vía) |

\* La purificadora es T4 en el catálogo, pero la base no tiene todavía nivel T4 de energía ni mesa T4. Va como T3 hasta
que exista; es una línea en su YAML.

**Generador de combustión** (base, T2, hecho en código como los demás generadores): quema `fuel` de su depósito. Se
ajusta para que la ruta carbón → crudo → combustible → RE rinda más que quemar el carbón en el generador de carbón, para
que la cadena valga la pena, pero que siga pagando la energía de la licuadora y la refinadora. La regla de BALANCE
(ningún renovable por encima del combustible de su nivel) sigue en pie; por eso la biomasa no da crudo en la 4B.

**Generador de lava**: además del cubo, acepta lava en su depósito (por caras o cubo), con el mismo rendimiento por mB.

**Extrusora sin gastar**: una receta puede pedir un fluido **presente** sin gastarlo (`catalyst: {lava: 1000, water:
1000}`): hace falta tener al menos esa cantidad dentro.

### 5.6 Arte

Con la skill minecraft-models, como en la 4A, y con el visto bueno de Sack antes de compilar:
- modelos apagado y encendido de las ocho máquinas, los tres tanques, la bomba y el generador de combustión;
- un **modelo genérico** y un **fondo genérico** por tipo, para los bloques que haga el dueño sin arte propio;
- iconos de los fluidos y el dibujo de los depósitos en los menús.

### 5.7 Pruebas y banco

- Unitarias de todo lo anterior, con los casos de los antiobjetivos: caída a mitad de un paso de fluido, bomba en zona
  protegida, archivo roto, bloque borrado que no vuelve, ranuras reducidas sin pérdida.
- Banco Docker con bots en 26.1.2 y por RCON en 26.3, como la 4A. Medida de rendimiento con 100 máquinas de fluidos y 20
  bombas.
- Prueba en el cliente de Sack.

## 6. Decisiones de Sack (2026-12-03)

1. La 4B sigue: fluidos, sus ocho máquinas, la lavadora y las salidas con probabilidad.
2. Tanque y bomba entran ya en la 4B.
3. Van en la base.
4. Cada bloque es un archivo YAML que el dueño del servidor puede ajustar, crear o quitar. Un archivo por bloque.
5. Las piezas que se mueven en las máquinas encendidas quedan para después.

## 7. Decisiones mías (Sack puede cambiarlas al aprobar)

1. Fluidos como depósitos internos (enfoque A).
2. Las caras sirven para ítems y fluidos a la vez.
3. Cambiar bloques, ranuras o depósitos pide reiniciar; lo demás, `/rpgu reload`.
4. Lista `.copied` para no devolver bloques borrados, y multiplicadores globales en `config.yml`.
5. Lo que queda fuera al reducir ranuras o depósitos se guarda escondido, no se borra.
6. Los fluidos de 5.2 y las recetas de 5.5. La purificadora va como T3 hasta que exista el T4.
7. Entran el generador de combustión y la lava líquida en el generador de lava.
8. Solo cubos, sin botellas.
9. Los dispositivos de la base que ya existen pasan a YAML más adelante, en una parte pequeña aparte.

## 8. Tamaño y orden

Es la parte más grande hasta ahora. Propongo **dos planes**, cada uno con sus pruebas y su banco:

1. **4B-1 · Bloques en YAML.** El cargador, la carpeta, `.copied`, los multiplicadores, el reinicio frente a la recarga,
   el contenido escondido y las cinco máquinas de la 4A en el formato nuevo. Al acabar, la 4A funciona igual, pero desde
   archivos.
2. **4B-2 · Fluidos.** `core_fluids`, la tabla, los cubos, el paso por caras, el tanque, la bomba, las salidas con
   probabilidad, las ocho máquinas, los dos generadores y el arte.

Después, una parte pequeña para pasar a YAML los dispositivos de la base.

## 9. Lo que se deja al constructor

- Nombres de clases y la forma exacta del cargador, dentro de 5.1.
- Los números finales de cada receta y de cada bloque, dentro de 5.5 y de las reglas de BALANCE.
- Cómo la bomba recorre su zona por partes, dentro del presupuesto del planificador.
- El orden de las tareas dentro de cada plan.
