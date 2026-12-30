# QA de RPGRoll Cooking 0.8.0

Macetas, enrejados, invernadero, cruces, estaciones del año y eventos para otros plugins. Jar de desarrollo. Bancos con Docker: Paper
26.1.2 (bots, con RPGRoll-Seasons 1.1.10) y Paper 26.3 (cliente de Java). Los dos arrancan sobre los datos de la 0.7.0: se crean las tres
estaciones nuevas y `crops/_garden.yml`, sin errores. Los cruces y las estaciones del año vienen apagados.

## Bots (Paper 26.1.2, 2026-12-29)

| Caso | Resultado |
|---|---|
| Sembrar en una maceta puesta sobre piedra | PASS |
| Un árbol en maceta | PASS, no se planta y lo dice |
| Romper la maceta con la planta encima | PASS, vuelven una maceta y una semilla |
| Enrejado al lado de una trepadora | PASS, de ×1 a ×1,25 |
| Enrejado quitado por fuera (`/fill`) | Seguía contando; corregido, y repetido con PASS |
| Invernadero de 9 × 5 × 4 entre dos chunks | PASS, la vainilla pasa de ×0,5 a ×1 |
| Un hueco en el techo | PASS, el menú da sus coordenadas y deja de proteger; tapado, vuelve |
| Servidor cortado de golpe (mundo guardado antes) | PASS, invernadero y enrejado siguen valiendo |
| Tomate cosechado junto a chile, con el cruce al 100 % para la prueba | PASS, tres semillas de pimiento en tres cosechas |
| Invierno y verano con Seasons | PASS, ×0,5 y ×1,25 sobre la primavera; dentro del invernadero no cambia |
| `CropHarvestedEvent` y `DishCookedEvent` | PASS, uno por cosecha y uno por tanda |

## Cliente de Java 26.3 (2026-12-29)

| Caso | Resultado |
|---|---|
| Macetas, enrejados y controlador puestos, con plantas | PASS |
| Menú del invernadero, en marcha y con un hueco | PASS |
| Ficha de planta dentro del invernadero y junto a un enrejado | PASS |

## Sin comprobar

- Maceta con hacha o cubo en la mano, en un servidor: solo en las pruebas automáticas.
- Rendimiento con muchos invernaderos a la vez.

## Con otros módulos (0.8.1, 2026-12-29)

Con permiso de Sack. RPGRoll-Lib 1.1.22 (`common.crop.CropAdapter`), Machines 1.1.18, Workers 1.1.16 y Traders 1.0.3. Furniture no cambia: ya
ofrecía sus almacenes por la Lib (`ItemContainers`) y Cooking los lee. Bots en Paper 26.1.2, los siete módulos a la vez:

| Caso | Resultado |
|---|---|
| La Granja cosecha tomate, fresa y maíz a su cofre y los deja plantados | PASS |
| Un trabajador granjero cosecha tomate y lo replanta | PASS |
| Lo que carga, tras cortar el servidor de golpe | PASS, lo sigue cargando |
| Lo deja en su almacén | PASS, con lo demás que llevaba |
| El molino gasta el trigo de una encimera de Furniture pegada a él | PASS |
| Encargos de cocinar, de cosechar y de entregar una sopa de calidad distinta de la normal | PASS |

Lo que recogen una máquina o un trabajador no lleva los puntos de quien cosecha a mano, no da cruces y no cuenta para los encargos. El abono
de la Granja sigue siendo solo para los cultivos del juego. De los muebles se saca, pero no se guarda en ellos, y solo cuentan los que tocan
una estación. Una tanda que acaba con quien la encargó desconectado no cuenta para su encargo.

Comprobado después, el mismo día:

| Caso | Resultado |
|---|---|
| Un vecino pone su molino pegado al mueble de otro | PASS, no gasta el trigo; la dueña sí |
| MariaDB 11.8: niveles, especialidad y recetas aprendidas, tras reiniciar | PASS |
| Cliente 26.3: tableros con encargos de cocina y de campo, aceptar y entregar una sopa | PASS |
| Cliente 26.3: textos del invernadero y de la planta al pasar el ratón | PASS |

Sin comprobar: los cajones de RPGRoll-Utilities, que entran por el mismo camino que los muebles, y los restaurantes y concursos sobre MariaDB,
de los que solo se vio que crean sus tablas.
