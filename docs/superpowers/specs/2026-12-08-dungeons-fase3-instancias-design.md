# RPGRoll-Dungeons — fase 3: instancias (diseño)

Fecha: 2026-12-08. Parte de la expansión de Dungeons (prompt maestro del 2026-12-03). La auditoría está en
`2026-12-03-dungeons-auditoria.md`; la fase 2 (ruinas naturales, 1.2.0) ya está publicada y desplegada en main.

## 1. Qué y por qué

El prompt pide mazmorras instanciadas: individuales y de grupo, en mundos o regiones aparte, con acceso por portal,
NPC o comando, límite de jugadores, checkpoints, reconexión, temporizadores, reinicio y limpieza segura. La auditoría
añade D16 (pegar una estructura escribe todos los bloques en un solo tick) y D17 (quien se desconecta queda fuera).

Hoy cada mazmorra es un sitio fijo con coordenadas absolutas y solo admite un grupo a la vez (`activeSessions` va por
id de mazmorra; los demás esperan en cola). La tienda y la documentación la venden como «instancias por grupo», y no
las hay. Los packs tampoco traen la construcción: el administrador la levanta y ajusta las coordenadas a mano.

Decisiones de Sack (2026-12-08):

- **Dónde:** un mundo vacío con parcelas separadas (enfoque A). Ni un mundo por instancia ni copias en el mundo normal.
- **Si el servidor se reinicia o se cae con un grupo dentro:** la corrida se retoma en el último checkpoint.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**

- Varias corridas a la vez de la misma mazmorra, cada una en su parcela, para un jugador o para un grupo.
- Una mazmorra pasa a instanciada con `mode: instanced` en su YAML. Sin esa línea sigue como sitio fijo, igual que hoy.
- La instancia se construye desde una plantilla con coordenadas relativas, que sale de la construcción del
  administrador (`/dungeonadmin instance capture`) o viene hecha en un archivo `.nbt`.
- Pegado por tandas con tope de bloques por tick (D16), también para el pegado de estructuras del administrador.
- Reconexión (D17): quien se desconecta conserva su sitio unos minutos y vuelve a donde estaba.
- Retomar tras reinicio o caída: el grupo vuelve a la última sala alcanzada, con la parcela reconstruida.
- Acceso por comando (el de hoy), por portal (una región que marca el administrador) y por NPC propio.
- Límite de instancias en total y por mazmorra; si no hay parcela libre, cola.
- Temporizador de corrida opcional (`time-limit` de la mazmorra).
- Reinicio de la corrida por el líder y reinicio forzado por el administrador.
- Limpieza segura: al acabar se retiran las criaturas y los objetos sueltos de la parcela; al reutilizarla, el pegado
  escribe también el aire.
- Una mazmorra de ejemplo instanciada con su plantilla, para venderla y para el banco (ver §5.9).

**No objetivos (fases posteriores)**

- Votación de reinicio, espectadores, preparación y selección de dificultad en grupo: fase 7 (progresión y grupos).
- Mazmorras procedurales: fase 4. Esta fase deja listo lo que la 4 necesita (parcelas, pegado por tandas, plantillas).
- Trampas de RPGRoll-Traps dentro de una instancia: fase 5.
- Retomar tras reinicio en mazmorras de sitio fijo. Allí la reconexión sí aplica, pero tras una caída se sigue
  abandonando y devolviendo como hoy: un sitio fijo con cola no puede quedar reservado para un grupo ausente.
- Plantillas para los tres packs (`cripta_de_los_reyes`, `mareas_gruta_del_naufragio`,
  `jade_templo_de_los_nueve_sellos`): fase 8 (catálogo).
- Integración con Citizens, FancyNpcs u otros plugins de NPC.

**Antiobjetivos (fracaso aunque funcione)**

- Que entrar a una mazmorra cause un tirón de lag visible en main (cargar mundos, pegar todo en un tick).
- Que un jugador pierda su inventario o sus objetos por una caída, una desconexión o la limpieza de una parcela.
- Que se toque un bloque de los mundos originales al crear, reiniciar o limpiar una instancia.
- Que una mazmorra de sitio fijo que ya funciona cambie de comportamiento sin que su YAML lo pida.
- Exigir RPGRoll Structures, una Lib más nueva que la 1.1.14 o WorldEdit para usar instancias.

## 3. Condiciones

1. **Lib 1.1.14.** `BlockSources.read(File)` lee `.nbt` (y `.schem` con WorldEdit) y da los bloques sin aire, con su
   `TileState` cuando lo tienen. Se usa tal cual. El pegado por tandas vive en Dungeons, no en la Lib: así nadie tiene
   que actualizar la Lib, y Dungeons sigue sin exigir Structures.
2. **Paper 26.1.1 / 26.1.2 y 26.3.** La API trae `WorldCreator`, `ChunkGenerator` (mundo vacío), `Mannequin` (para el
   NPC), `StructureManager` (`createStructure`, `fill`, `saveStructure`) y tickets de chunk por plugin.
3. **Crear el mundo de instancias en main** lo decide Sack al desplegar. El nombre se configura.
4. **Main va justo de TPS** (10-15 en horas malas, por el host). El tope de bloques por tick va en la configuración, y
   el banco mide su efecto.
5. **Otras sesiones** trabajan en Utilities y Combat en este repo. Esta fase va en el worktree
   `E:\Dev\scratchpad\rpgroll-dungeons-fase3` (rama `dungeons-fase3`).
6. **Bedrock** quedó de lado en Sackito desde el 2026-11-16. Los menús nuevos son de inventario; se anota como sin
   probar con un cliente Bedrock.

## 4. Enfoques

| Enfoque | Gana | Cuesta |
|---|---|---|
| **A. Mundo vacío con parcelas (elegido por Sack)** | Nunca se carga un mundo en plena partida. Retomar es volver a pegar. Los mundos originales no se tocan. | Pegar una mazmorra grande tarda unos segundos; el mundo crece en disco hasta el máximo de instancias a la vez. |
| B. Un mundo por instancia | Aislamiento total; limpiar es borrar una carpeta. | Cargar un mundo bloquea el hilo principal en cada entrada; deja carpetas sueltas tras una caída. |
| C. Copias en el mundo normal | Lo más simple. | Choca con «proteger mundos originales» y con los 38 datapacks de main. |

**Plantilla:** archivo `.nbt` vanilla con coordenadas relativas, frente a copiar en vivo la región de la construcción
original cada vez. Se elige el archivo: se puede llevar en un pack, no obliga a tener cargados los chunks originales y
sirve igual para la fase 4. La captura desde la construcción original es solo la forma cómoda de producir ese archivo.

## 5. Diseño

### 5.1 El YAML de una mazmorra instanciada

```yaml
id: trial_of_ash
mode: instanced            # sin esta línea: sitio fijo, como hoy
template: trial_of_ash.nbt # opcional; por defecto instances/templates/<id>.nbt
time-limit: 40m            # opcional; 0 o sin poner = sin límite
max-instances: 3           # opcional; tope de corridas a la vez de esta mazmorra
bounds: { world: world, min-x: ..., max-z: ... }  # obligatorio en instanced
rooms: ...                 # coordenadas como hoy, en la construcción original
```

Las coordenadas de salas, objetivos (`ACTIVATE_MECHANISM`), jefes y acciones siguen escritas en la construcción
original, como hoy, así que una mazmorra existente pasa a instanciada sin reescribir nada. La esquina mínima de
`bounds` es el origen de la plantilla: un punto `(x, y, z)` del YAML cae en la parcela en
`(x - min-x + origen.x, y, z - min-z + origen.z)`. La altura no cambia, para que la construcción quede a la misma Y.

`lobby` no se usa en instanced: el grupo espera donde está mientras se pega la parcela.

El validador (`/dungeonadmin validate`) añade estos problemas para instanced: sin `bounds`, sin plantilla, plantilla
de distinto tamaño que `bounds`, plantilla más grande que la parcela, y salas o puntos fuera de `bounds`. Una
mazmorra instanced con problemas graves no se puede jugar (como hoy con `playable`).

### 5.2 Configuración: `instances.yml`

```yaml
world: rpgroll_instances     # se crea vacío al arrancar si no existe
plot-spacing: 1024           # bloques entre orígenes de parcela; la plantilla + 32 de margen tiene que caber
max-instances: 8             # total en el servidor
blocks-per-tick: 20000       # tope de escritura del pegado por tandas
reconnect-seconds: 300       # tiempo para volver tras desconectarse
resume-minutes: 30           # tiempo para retomar tras un reinicio, contado desde el arranque
keep-inventory: true         # al morir en una instancia no se suelta nada
```

Los valores son propuestas de Claude; el banco puede ajustar `blocks-per-tick`.

### 5.3 El mundo de instancias y las parcelas

- **Mundo:** generador vacío (ningún bloque, bioma `the_void`), sin criaturas naturales, sin ciclo de clima. Se crea
  o carga en `onEnable`, antes de que entre nadie. No es un mundo para jugar fuera de una corrida.
- **Parcelas:** índice `i` → origen `(i * plot-spacing, 0, 0)`; la Y de la plantilla se respeta (§5.1). Cada parcela
  guarda en `instances/plots.yml` su mazmorra, su estado (`free`, `building`, `in_use`, `reserved`) y la sesión que la
  ocupa.
- **Reutilización:** una parcela libre se reutiliza primero para la misma mazmorra; si no hay, se toma otra. El pegado
  escribe toda la caja, aire incluido, así que no hace falta vaciarla antes. Si la parcela tuvo una mazmorra más
  grande, se escribe aire también en la caja vieja. Los chunks solo están retenidos (ticket de plugin) mientras la
  parcela está en uso.
- **Protección:** quien entra al mundo de instancias sin corrida (por un `/tp`, una cama, un portal) vuelve a su punto
  de vuelta o al spawn del mundo principal, salvo con el permiso `rpgroll.dungeons.admin`. Dentro de una corrida
  rige `protect-blocks` como hoy.

### 5.4 Plantillas: capturar y pegar

- **Capturar:** `/dungeonadmin instance capture <id>` guarda la región `bounds` en `instances/templates/<id>.nbt` con
  `StructureManager` (bloques, contenido de cofres y entidades decorativas: marcos, soportes, cuadros). Es un comando de
  administrador de una vez y avisa del tirón de lag. Si la API limita el tamaño, se captura por trozos y se une en un
  solo archivo (lo decide el banco).
- **Pegar por tandas:** se lee la plantilla con `BlockSources.read` (fuera del hilo principal si es seguro; si no, al
  cargar la mazmorra) y se escribe la caja por capas, con `blocks-per-tick` como tope. Los bloques con contenido se
  escriben con su `TileState`. Las entidades decorativas van al final. Mientras se pega, el grupo ve el avance en una
  barra de jefe; al terminar, entra en la primera sala.
- **D16:** el mismo pegado por tandas sustituye al pegado de un solo tick de las estructuras `NATIVE` y `CUSTOM` del
  administrador. `SCHEMATIC` sigue pasando por WorldEdit, que tiene su propio reparto.

### 5.5 Corridas en paralelo

- `activeSessions` pasa a ir por id de sesión. Cada `DungeonSession` sabe su parcela (o ninguna, en sitio fijo) y
  traduce los puntos del YAML con el desplazamiento de §5.1. Todo lo que hoy llama a `toLocation()`, comprueba
  `bounds` o compara coordenadas de un mecanismo pasa por esa traducción.
- Lo que hoy pregunta por «la sesión de la mazmorra X» (comandos, placeholders, menú) pasa a «las sesiones de X» o
  «la sesión de este jugador».
- **Límites:** si no quedan parcelas (`max-instances` total o de la mazmorra), el grupo entra en la cola de esa
  mazmorra, con el mismo comportamiento que la cola de hoy.
- **Individual o de grupo:** sale de `min-players` y `max-players`, como hoy. Un jugador solo usa el grupo temporal
  que ya crea Guilds.

### 5.6 Reconexión (D17), en las dos modalidades

- Al desconectarse, el jugador pasa a **ausente** en lugar de salir. No cuenta para la derrota del grupo ni para el
  escalado. Si vuelve antes de `reconnect-seconds`, aparece en la sala actual (o en el checkpoint, si estaba muerto).
- Si se le acaba el tiempo, sale de la corrida como hoy hace `leave`.
- **Todo el grupo ausente:** en instanced, la corrida se **suspende** (§5.7). En sitio fijo, al acabar el plazo se
  abandona, como hoy.

### 5.7 Suspender y retomar (instanced)

La corrida se guarda en `instances/sessions/<id-de-sesión>.yml` (escritura atómica con `AtomicFiles`) cada vez que
cambia el checkpoint, un miembro o la dificultad. Se guarda:

- mazmorra, dificultad y parcela;
- miembros, sala de checkpoint, reintentos usados y vidas compartidas;
- hora de inicio y contribución de daño (para el botín por contribución).

No se guarda el avance dentro de la sala: al retomar se empieza la sala del checkpoint desde cero.

**Suspender** (todo el grupo ausente, o al apagar el servidor con un grupo dentro):

1. Se retiran las criaturas de la corrida.
2. La parcela queda `reserved`.
3. Los jugadores que siguen conectados vuelven a su punto de vuelta (`ReturnPoint`, como hoy).

Ningún paso programa tareas: en el apagado, programar tareas falla.

**Retomar**, cuando entra un miembro antes de `resume-minutes`, contados desde el arranque o desde la suspensión:

1. Se teletransporta al jugador fuera del mundo de instancias, si entró allí.
2. Se vuelve a pegar la parcela.
3. La corrida sigue en la sala del checkpoint con los miembros conectados. Los demás se suman al entrar, como en la
   reconexión.

**Plazo vencido:**

1. La corrida se abandona y se libera la parcela.
2. Cada miembro vuelve a su punto de vuelta al conectarse, como hoy.
3. No hay recompensa ni enfriamiento.

### 5.8 Acceso: comando, portal y NPC

- **Comando:** `/dungeon join <id> [dificultad]` como hoy. Se añade `/rpgdungeons` como otro nombre del mismo comando.
- **Portal:** `/dungeonadmin portal set <id>` toma la región entre los dos últimos bloques que el administrador marcó
  con clic (izquierdo y derecho) con la vara de Dungeons. Al pisar la región, el líder ve el menú de entrada de esa
  mazmorra (dificultad y confirmar). Los demás ven a quién esperar. Se guarda en `instances/portals.yml`.
  `portal remove|list` para gestionarlos.
- **NPC:** `/dungeonadmin npc create <id>` crea un `Mannequin` en la posición del administrador, invulnerable, quieto,
  con el nombre de la mazmorra y una marca en su PDC. Al hacer clic derecho abre el mismo menú que el portal.
  `npc remove` quita el NPC que mira el administrador. Persiste como entidad del mundo, sin archivo aparte.

### 5.9 Temporizador y reinicio

- **Temporizador:** con `time-limit`, la corrida acaba en derrota al vencer. Se muestra el tiempo restante en la barra
  de jefe. El tiempo no corre mientras la corrida está suspendida.
- **Reinicio por el líder:** `/dungeon restart` (o un botón en el menú de la corrida) vuelve a pegar la parcela y
  empieza en la primera sala, sin gastar reintentos. Solo en instanced. La votación llega en la fase 7.
- **Reinicio del administrador:** `/dungeonadmin instance reset <id-de-sesión|mazmorra|all>` abandona las corridas
  indicadas, devuelve a los jugadores y libera las parcelas. `/dungeonadmin instance list` muestra parcelas, estado,
  grupo y sala.

### 5.10 Inventarios y limpieza

- Con `keep-inventory: true` (por defecto), morir en el mundo de instancias no suelta objetos ni experiencia.
- La limpieza de una parcela retira solo entidades que no son jugadores dentro de su caja, y nunca mientras un miembro
  de la corrida esté dentro. Si `keep-inventory` está desactivado, los objetos sueltos de jugadores se devuelven al
  dueño antes de limpiar.
- El botín de la corrida no cambia: sigue entregándose como hoy, al completar.

### 5.11 La mazmorra de ejemplo

`trial_of_ash` (ya en `resources/dungeons`) pasa a `mode: instanced`, con su plantilla `.nbt` generada por un script
en `tools/dungeons/`, como la Cripta olvidada. El diseño fino de la construcción es de Claude (contenido delegado). La
de `goblin_den` se queda de sitio fijo, para que el banco pruebe las dos modalidades.

### 5.12 Comandos y permisos nuevos

| Comando | Permiso |
|---|---|
| `/dungeon restart` | líder de la corrida |
| `/dungeonadmin instance capture\|list\|reset` | `rpgroll.dungeons.admin` |
| `/dungeonadmin portal set\|remove\|list` | `rpgroll.dungeons.admin` |
| `/dungeonadmin npc create\|remove` | `rpgroll.dungeons.admin` |
| `/rpgdungeons` (alias de `/dungeon`) | los mismos que `/dungeon` |

Mensajes nuevos en `lang/es.yml`, `en.yml` y `pt_BR.yml`. Main tiene `es.yml` y `pt_BR.yml` traducidos a mano: el
despliegue tendrá que añadir las claves nuevas sin pisarlos, como en la 1.2.0.

## 6. Qué cambia frente a la auditoría

- D16 se resuelve aquí (§5.4), como se dejó al cerrar la fase 2.
- D17 se resuelve aquí (§5.6 y §5.7).
- La versión será la **1.3.0**: cambia el modelo de corridas.
- Notas para quien ya la compró: sus mazmorras siguen de sitio fijo. Lo único que cambia sin pedirlo es la
  reconexión: quien se desconecta ya no sale al momento, sino tras `reconnect-seconds`.

## 7. Orden de trabajo

1. **Prueba desechable en el banco** (26.1.2 y 26.3): crear el mundo vacío, capturar una región de unos 120×60×160 con
   `StructureManager` (tiempo y si la API limita el tamaño) y pegarla por tandas a 20 000 bloques por tick. Medir el
   TPS y comprobar que los cofres conservan el contenido. Si algo falla, se para y se vuelve a Sack.
2. Traducción de coordenadas y sesiones por id (sin parcelas todavía; las pruebas de sitio fijo siguen en verde).
3. Mundo de instancias, parcelas y `plots.yml`.
4. Pegado por tandas y captura; D16 para el pegado del administrador.
5. Entrada instanced: límites, cola, barra de avance, entrada a la primera sala, limpieza al acabar.
6. Reconexión en las dos modalidades.
7. Suspender y retomar, con su archivo.
8. Temporizador, reinicio del líder y comandos de administrador.
9. Portal y NPC con su menú de entrada.
10. `trial_of_ash` instanciada y su plantilla.
11. Banco completo: dos grupos a la vez en la misma mazmorra, desconectar y volver, matar el servidor a mitad
    (`docker kill`) y retomar, plazo vencido, cola llena, portal, NPC, reinicio del líder, protección del mundo,
    inventario al morir, sitio fijo sin cambios, TPS durante el pegado, en 26.1.2 y 26.3.
12. Docs, CHANGELOG 1.3.0 y notas de tienda, sin publicar. Compilar el jar de venta, publicar y desplegar se hace solo
    con el sí de Sack, y crear `rpgroll_instances` en main también.

## 8. Lo que decide quien construye

- Estructura de clases y nombres, mientras se respeten los formatos de §5.
- Cómo se reparte el pegado por capas y cómo se lee la plantilla sin bloquear el hilo principal.
- El texto y la forma del menú de entrada y de la barra de avance.
- El diseño de la construcción de `trial_of_ash`.
- Ajustes de los valores por defecto de `instances.yml` que el banco aconseje, anotados en el ledger.
