# RPGRoll Utilities — Dispositivos de la base en YAML (diseño corto)

Fecha: 2026-12-04. Aprobado por Sack en la conversación («Me parece bien»). Sigue al diseño de la 4B
(`docs/superpowers/specs/2026-12-03-utilities-fase4b-fluidos-design.md`, objetivo 9 y sección 8): es la «parte pequeña» que
queda antes de la 4C.

## Para qué

La 4B-1 hizo que cada máquina sea un archivo `blocks/<id>.yml` que el dueño del servidor edita, copia, apaga o borra. Los
tanques y la bomba ya nacieron así en la 4B-2. Quedan 15 dispositivos de la base en código, con sus números en
`energy.yml` y sus recetas en `recipes.yml`. Al terminar, todos los bloques del plugin se manejan igual: un archivo por
bloque, con las mismas reglas.

## Objetivos

- Los 15 dispositivos pasan a `utilities/src/main/resources/blocks/<id>.yml`, con las reglas de la 4B-1: `.copied`, qué se
  aplica con `/rpgu reload` y qué al reiniciar, `enabled`, bloques quitados que se quedan quietos con su contenido, `recover`,
  `/rpgu blocks validate` y cabecera que explica los campos.
- Cada archivo lleva sus números, así que una copia puede ser distinta: por ejemplo, un generador de carbón más fuerte o un
  cable superconductor.
- Con los archivos de serie todo funciona exactamente igual que hoy: mismos ids, mismas cifras, mismas recetas y mismo arte.

## No objetivos

- El búfer de depuración (`DebugBufferType`, herramienta de administración), la batería portátil y el medidor de energía:
  son ítems o herramientas, no bloques de jugador.
- Comportamientos nuevos: un archivo crea bloques de un tipo que ya existe.
- Arte nuevo. Se reutilizan los modelos y fondos actuales.
- Multiplicadores globales para generadores: los de `config.yml` siguen aplicándose solo a las máquinas.
- Migrar un `energy.yml` o `recipes.yml` editado por un dueño: Utilities no está instalado en ningún servidor real.

## Antiobjetivos (aunque funcione, sería un fracaso)

- Un dispositivo ya colocado cambia de id, pierde contenido o energía, o deja de funcionar tras actualizar.
- Cambian las cifras o el equilibrio con los archivos de serie.
- Cambiar el nombre, el modelo, el menú o la receta pide reiniciar.

## Enfoques considerados

- **A. Todo en el archivo (elegido).** Identidad, aspecto, receta y números. Es lo que ya hacen máquinas, tanques y bomba.
- **B. Solo identidad, aspecto y receta; los números se quedan en `energy.yml`.** Descartado: una copia no podría tener
  cifras distintas, que es la razón de copiar.
- **C. Dejarlos en código.** Descartado: contradice el diseño de la 4B.

## Tipos y campos

Campos comunes, como en las máquinas: `type`, `enabled`, `tier` (1 a 3), `name` (es, en, pt_BR), `model`, `model_on`,
`menu` (si el tipo tiene menú) y `craft`. Si un número falta, vale el de su nivel en `energy.yml` o el de serie de abajo.

| Tipo | Archivos de serie | Campos propios |
|---|---|---|
| `cable` | `energy_cable_t1`, `_t2`, `_t3` | `transfer` (RE/t). Sin capacidad, menú ni `model_on`. Se cae como ítem normal que se apila |
| `generator_fuel` | `gen_coal`, `gen_biomass` | `re-per-tick` y `fuels` (ítem → ticks que dura). Carbón: COAL y CHARCOAL 1 600, COAL_BLOCK 16 000. Biomasa: la lista actual a 200 |
| `solar` | `solar_panel` | `re-per-tick` (de día, con luz de cielo 15 y sin tormenta) |
| `generator_lava` | `gen_lava` | `re-per-tick`, `re-per-bucket` y el depósito de lava actual |
| `generator_combustion` | `gen_combustion` | `re-per-tick`, `mb-per-tick` y el depósito actual |
| `battery` | `energy_cell`, `battery_bank`, `accumulator_industrial` | `capacity` y `transfer` |
| `charging_station` | `charging_station` | `capacity` y `transfer` |
| `table` | `station_tech_basic`, `station_industrial`, `station_advanced` | Solo `name`, `model`, `menu` y `craft` |

Reglas:

- **Cables:** cables de distintos archivos se conectan entre sí. Una red pasa como mucho el `transfer` de su cable más lento,
  como hoy. Un `model` propio tiene que seguir el formato de brazos: 6 indicadores de `custom_model_data` en el orden N, S, E,
  W, UP y DOWN.
- **Generadores:** `tier` elige el búfer y la transferencia de su nivel. Los de serie conservan el nivel que tienen hoy.
- **Mesas:** el tipo `table` solo admite esos tres ids, porque cada nivel de receta pide su mesa. No se pueden copiar ni
  apagar (`enabled: false` no es válido). La receta vanilla de la primera mesa sigue funcionando.
- **`energy.yml`:** se queda con `network` y `tiers`. Las secciones `coal`, `solar`, `lava`, `combustion` y `biomass` salen
  del jar. Si un `energy.yml` ya instalado las tiene, se ignoran con un aviso en el log.
- **`recipes.yml`:** las recetas de estos 15 bloques salen del jar y pasan al `craft` de cada archivo. Si un id está en los
  dos sitios, se aplica la misma regla que la 4B-1 dio a las máquinas.
- **Sin campos en un tipo** (por ejemplo `capacity` en un cable): el campo se ignora, como en la 4B-1.

## Lo que se deja al constructor

- Cómo se reparten los tipos actuales en clases y si `FuelGenerator` se generaliza o se mantiene con dos subclases.
- El texto de las cabeceras de los archivos, siguiendo el estilo de `tank_basic.yml` y `pump.yml`.
- Los nombres exactos de las pruebas.

## Cómo se comprueba

- Pruebas unitarias: cada archivo de serie da el mismo tipo, los mismos ids y las mismas cifras que el código de hoy; una copia
  con otras cifras funciona; un campo inválido omite el bloque y uno que el tipo no usa se ignora; una mesa copiada o apagada no es válida; el `energy.yml` viejo
  avisa.
- Banco con bots: la base del banco de la 4B-2, tras actualizar, mantiene todos los dispositivos colocados con su energía y su
  contenido, y la cadena de energía (generadores, cables, baterías, estación y mesas) da las mismas cifras. Un cable y un
  generador copiados funcionan.
- Cliente de Sack: solo si cambia algo visible. Con el arte reutilizado no debería hacer falta.
