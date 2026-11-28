# RPGRoll Utilities — Banco de QA

Cómo levantar el banco en Docker y repetir las pruebas de la fase 1. El banco de la tarea 13 vive en
`E:\Dev\scratchpad\utilities-qa-20261126` (scripts en `scripts/`, resultados en `resultados/` y `perf/`).

## Qué hace falta

- Docker Desktop y la imagen local `eclipse-temurin:25-jre`.
- Paper:
  - **26.3 build 262**, de la API oficial de PaperMC (`fill.papermc.io/v3/projects/paper/versions/26.3/builds/262`).
    Hay que comprobar el sha256 que da la API.
  - **26.1.2 build 74**, solo para la repetición en 26.1.
- Plugins:
  - RPGRoll-Lib 1.1.13 y el jar de desarrollo de Utilities (`./gradlew :utilities:jar -Prpgroll.dev=true`).
  - GriefPrevention 16.18.7.
  - WorldEdit y WorldGuard: 7.4.5 y 7.0.18 en 26.1.2; 7.4.6 y 7.0.21 en 26.3. WorldEdit 7.4.5 tumba Paper 26.3
    al arrancar (`NoCapablePlatformException`), y sin WorldEdit, WorldGuard no habilita.
- Node con mineflayer (`NODE_PATH=E:/Dev/SackitoNetwork/e2e/bot/node_modules`), Python 3 y un JDK en el equipo
  (para `TickTimes.java`).

## Montaje

1. Carpeta del servidor montada en `/data`.
   - El mundo va en un volumen de Docker (`/data/world`).
   - La carpeta del plugin también (`/data/plugins/RPGRoll-Utilities`).
   - La base SQLite **nunca** va en el montaje de Windows: en modo WAL no se lee bien a través de él.
2. Puertos, solo en 127.0.0.1:
   - 25645 → 25565 (juego);
   - 25646 → 25575 (RCON);
   - 25648 → 25648 (JMX).
3. Arranque con `sh /data/start.sh`, que lee `bench.env`:
   - `JAR=` el jar de Paper;
   - `EXTRA=` las opciones extra de la JVM.

   Lleva siempre `-Drpgroll.devmode=true`: el jar de desarrollo solo se salta la licencia con esa propiedad. Lleva
   también JMX sin autenticación en el puerto 25648, que el banco usa para medir cada tick.
4. `server.properties`:
   - `online-mode=false`, `level-type=minecraft:flat`, `difficulty=peaceful`, `spawn-protection=0`;
   - `pause-when-empty-seconds=-1`: si no, el servidor se pausa sin jugadores y la carga no tickea;
   - `enable-jmx-monitoring=true` y RCON con una clave aleatoria (`rcon.txt`).
5. `bukkit.yml`: `connection-throttle: -1`. GriefPrevention: `Spam.LoginCooldownSeconds: 0`. Sin esto, los bots
   que entran seguidos se quedan fuera.
6. `config.yml` de Utilities con `debug.test-devices: true`. Se copia al volumen con `docker cp` antes del primer
   arranque.
7. Jugadores de prueba:
   - `QaAdmin` es op;
   - `QaDueno`, `QaOtro` y `QaCarga01..30` no lo son. Op salta permisos y terrenos.

```
docker create --name utilities-qa -p 127.0.0.1:25645:25565 -p 127.0.0.1:25646:25575 -p 127.0.0.1:25648:25648 \
  -v "E:/Dev/scratchpad/utilities-qa-20261126/server:/data" -v utilities-qa-world:/data/world \
  -v utilities-qa-db:/data/plugins/RPGRoll-Utilities -w /data eclipse-temurin:25-jre sh /data/start.sh
```

## Pruebas

`node scripts/qa.js <paso>`. Cada paso deja `resultados/<paso>.json`.

| Paso | Qué cubre |
|---|---|
| `base` | 3.1–3.3: colocar, display, inspect; 64 piedras, `/stop` y arranque; romper, ítem ligado, volver a colocar. `BX=<n>` lo desplaza en x. |
| `caida` | 3.4: `-Drpgu.test.haltAfterJournal=true` mata la JVM tras el diario de la rotura. |
| `guardas`, `gp` | 3.5 pistones, TNT y tolvas; 3.6 ajeno y `/rpgu trust`; 3.7 terreno de GriefPrevention (`gp`, con pala de oro). |
| `we` | 3.8: `//set air`, recarga del chunk, `machine list` y `machine recover`. |
| `admin` | Botones del menú de admin: pausa, reanudar y eliminar con confirmación. |
| `guardado` | Guardado al cerrar el menú y al salir. Necesita `flush-seconds: 3600` en `storage.yml`. |
| `rollback` | Caída tras colocar un ítem ligado: re-ligadura con `getChunkAtAsync` sobre un chunk descargado. |
| `copia` | Dispositivo reclamado más un ítem ligado a la vez: `device.copy-rejected`. |
| `backup` | 3.9: `/rpgu backup`, `/rpgu restore <copia> confirm` y reinicio. |

Carga: `node scripts/carga.js forceload`, luego `colocar` (30 bots, 40 cada uno) y `contar`. Después, con el
servidor parado:

1. `python -I scripts/llenar.py <copia de data.db>`: 9 pilas distintas por dispositivo.
2. `docker cp` de la base de vuelta al volumen.

Medición: `node scripts/medir.js 300 <nombre>` (JMX, un dato por tick) y `python -I scripts/pico.py perf/<nombre>.csv`
para el pico del volcado.

## Trampas

- Mineflayer 4.39 solo habla 26.1.
  - En Paper 26.3, con ViaVersion y ViaBackwards 5.12.3, el bot entra, pero el servidor lo echa con el primer
    paquete de posición («Invalid move player packet received»).
  - Sin paquetes de posición no lo echa, pero el servidor rechaza todas las colocaciones, también las de bloques
    vanilla.
  - Por eso las pruebas con bots se hicieron en 26.1.2.
  - El ViaVersion 5.12.3-SNAPSHOT del banco de Structures no casa con ViaBackwards 5.12.3.
- RCON devuelve la respuesta antes de que lleguen las respuestas asíncronas: `backup`, `audit`, `machine list` y
  `spark`. Por RCON salen vacías. Hay que pedirlas desde un jugador (el admin).
- `execute if block` y el recuento de entidades solo valen con el chunk cargado. Hay que tener un jugador cerca o
  usar forceload.
- Un jugador de pie en el bloque impide colocar ahí. No hay que confundirlo con el rechazo de GriefPrevention.
- Para leer la base, copiar `data.db`, `-wal` y `-shm` con `docker cp`. Para escribirla, parar el servidor antes.
- MySQL no se prueba en este banco.
