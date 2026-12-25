# IA de criaturas, tercera parte: seguir el rastro, cortar el paso y rodear (Mobs 1.12.0)

Pedido por Sack el 2026-12-25: «Si» a escribir el diseño de una versión con búsqueda por dirección, cortar el paso y ataque
en equipo. **Aprobado el 2026-12-25: «Si».** Continúa `2026-12-22-mobs-ia-design.md` y `2026-12-23-mobs-ia-2-design.md`; sus
escenarios siguen valiendo.

## Para qué

Leyendo `mobs/ai` en la 1.11.4:

- **Te pierde y busca al azar.** Va a donde te vio y luego elige puntos sueltos a 3-7 bloques. Correr en línea recta y doblar
  una esquina basta para librarse siempre.
- **Persigue tu sitio, no tu camino.** Solo los ataques con `lead` cuentan con que te mueves. Correr en círculo deja a todo el
  grupo en fila detrás.
- **Se amontonan.** Los perfiles sin turnos llegan todos por el mismo lado. En los que se turnan (`pack`), el turno lo da un
  reloj: no aprovecha que estés mirando a otro.

Se busca que huir pida pensar (cambiar de dirección, cortar la vista dos veces) y que un grupo parezca un grupo.

**No es:** más vida ni más daño, más atacantes a la vez, saber dónde estás sin verte, ni cambios en los jefes.

## Caminos posibles

1. **Tres claves nuevas en los perfiles, dentro del cerebro actual (elegido).** Cada una se enciende por separado, se prueba
   sin servidor y la heredan Dungeons, Disasters, Seasons y las criaturas de otros plugins.
2. Un director por grupo que reparta papeles: coordina mejor, pero es otro sistema con su propio estado, no mejora a la
   criatura que va sola y cuesta más explicarlo en un YAML.
3. Cambiar solo números de los perfiles: ninguno de los de ahora produce estas conductas.

## 1. Seguir el rastro (`senses.track`)

- Mientras te ve, recuerda hacia dónde vas: tus posiciones **vistas** del último segundo y medio. Por debajo de 1 bloque/s no
  hay rumbo; por encima de 12 tampoco (teletransporte, élitros).
- Al perderte va al último sitio, como ahora. Después mira 6 bloques más allá en tu rumbo, y luego 10 bloques a un lado y al
  otro (35°). Si no te encuentra, busca alrededor como hoy hasta que se acaba `memory`.
- Si varias te pierden a la vez, se abren en abanico: recto, 45° a cada lado y 90° a cada lado. De la sexta en adelante buscan
  como hoy.
- Ya antes sabía por dónde vas durante el segundo siguiente a perderte. El rumbo sale de ese último tramo: si doblas una
  esquina, dobla contigo (corregido el 2026-12-25 en el banco; con el rumbo de antes de doblar, una esquina bastaba).
- Lo que hagas después no lo sabe: doblar otra esquina la despista. Quien solo te oyó busca como hoy.

## 2. Cortar el paso (`move.intercept`, de 0 a 1)

- Va a donde estarás, no a donde estás, si se cumple todo: te ve, estás a entre 4 y 16 bloques, vas a 2,5 bloques/s o más
  y tu rumbo cruza el suyo (entre 30° y 150°). Si huyes recto o vas hacia ella, no hay nada que cortar y va directa.
- Se adelanta `distancia / 5` segundos, como mucho 1,5, por el valor de `intercept`, y nunca más de 5 bloques.
- Las que esperan turno rodean ese punto en vez del tuyo: te encuentras a alguien delante.
- Si se atasca o ese sitio no vale (lava, vacío, pared), va directa durante 2 s.
- Se contrarresta cambiando de dirección. A menos de 4 bloques pelea como siempre.

## 3. Rodear en equipo (`group.surround`)

- **Entrar por el lado libre.** Si ya hay dos o más atacándote (a 4 bloques o menos) por el lado por el que llega, va al
  lado con menos compañeras, de cuatro posibles, y entra desde ahí. Lo intenta durante `patience`; después, recto.
- **Turnos con intención**, solo donde hay `attackers`. Al cambiar el turno, el primer puesto es para una a la que miras y el
  segundo para una a la que no. Si hay más puestos, se alternan. Entre iguales, la que más lleva esperando, así que a todas
  les toca.
- No cambia cuántas atacan a la vez ni cuánto dura el turno.

## Qué perfil lleva qué

| Perfil | `track` | `intercept` | `surround` |
|---|---|---|---|
| `brute` | sí | 0.4 | sí |
| `pack` | sí | 0.8 | sí |
| `assassin` | sí | 0.6 | no: ya entra por la espalda |
| `beast` | sí | 0.5 | no: ataca sola |
| `coward` | sí | 0 | sí |
| `bodyguard` | sí | 0 | no: se queda con los suyos |
| `archer` | sí | 0 | no: guarda la distancia |
| `berserk`, `stalker` | sí | 0 | no: también los usan la Bestia corrupta y la Serpiente abisal |
| `flyer`, `slime` | no | 0 | no: el juego decide cómo se mueven |
| Los demás de jefe | no | 0 | no |

Sin escribir la clave, todo sigue como hasta ahora: los perfiles propios de un servidor no cambian. Los de fábrica que nadie
editó se actualizan solos; los editados no se pisan. Las tres claves se explican en `ai/brute.yml`, como las demás.

## Escenarios nuevos

| # | Pasa esto | Hace esto |
|---|---|---|
| 33 | Corres recto y doblas una esquina | Llega a la esquina y sigue en tu dirección |
| 34 | Doblas dos veces sin que te vea | Se equivoca de camino |
| 35 | Te pierde estando tú quieto, o solo te oyó | Busca alrededor, como hoy |
| 36 | Te pierden cinco a la vez | Cada una mira hacia un lado |
| 37 | El rastro sale de su zona (`home`) | No la pasa: vuelve a casa como hoy |
| 38 | Corres de lado o en círculo | Va a cortarte |
| 39 | Huyes recto, o vas hacia ella | Va directa |
| 40 | Te teletransportas o usas élitros | No se adelanta: el rumbo se borra |
| 41 | El sitio al que se adelanta es lava, vacío o pared | Va directa |
| 42 | Llegan seis por el mismo lado | Dos entran y las demás buscan otro lado |
| 43 | Estás en un pasillo sin otro lado | Entra recto al acabarse `patience` |
| 44 | Miras a una de la manada | Te entra otra por donde no miras |
| 45 | Giras a mitad de turno | El turno no cambia hasta que acaba |
| 46 | Pelea en una sala de Dungeons | Corta y rodea; no busca, porque sabe dónde estás |
| 47 | Le pega alguien, comes, hay TNT o está malherida | Manda lo de siempre: esto va por detrás |

## Piezas que se tocan

- `Mind`: rumbo por jugador, puesto en la búsqueda y desde cuándo espera turno. `Brain`: las tres conductas. `Squads`: el
  reparto. `AiService`: los datos de los turnos y del abanico. `AiProfile` y `AiParser`: las claves, con sus topes y avisos.
- `/mobadmin ai` dice «cortando el paso» y «buscando un lado» en los idiomas del plugin.
- `docs/mobs/crear-criaturas.md` y la página de documentación.

## Pruebas

- Una prueba sin servidor por escenario, escrita antes que el código. Las de ahora tienen que seguir en verde.
- Banco 26.1.2 y 26.3 con un bot: rastro, corte y rodeo con `/mobadmin ai` y posiciones. Después, tu cliente.
- **Dificultad:** seis zombis y cinco esqueletos del Wither contra un bot quieto, y otra vez corriendo en círculo, versión
  1.11.4 contra 1.12.0, tres pasadas de cada. Quieto, el daño por minuto no puede subir más de un 15 %; si sube, se bajan los
  números. Corriendo subirá, que es lo que se busca: se anota cuánto.
- **Rendimiento:** 60 criaturas peleando. La IA 2 gastaba 0,38 ms por pasada; tope, 0,5.
- Las 14 criaturas propias de main usan perfiles de fábrica: se repite su medida con las que lleven uno que cambia.

## Fuera de esta versión

- **Curar a un aliado.** Pide una criatura curandera nueva, con modelo y un aviso que se pueda cortar, y alarga las peleas.
- Reaccionar a tu arma o a tu armadura; los jefes; warden, breeze, shulkers y guardianes; las criaturas naturales sin
  variante y las de generadores.

## Decisiones mías

- Los números de la tabla son de partida: los fija el banco.
- El rumbo sale solo de lo que la criatura ha visto, más ese segundo que ya tenía. Usar la posición real sería más fácil y se notaría como trampa.
- Los jefes no se tocan: sus tiempos (de 2 a 4 minutos) están recién medidos.
