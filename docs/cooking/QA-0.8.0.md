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

- MySQL/MariaDB: solo SQLite.
- Los textos al pasar el ratón por los menús nuevos: los del invernadero se leyeron con un bot, no en el cliente.
- Maceta con hacha o cubo en la mano, en un servidor: solo en las pruebas automáticas.
- Rendimiento con muchos invernaderos a la vez.

## Pendiente de permiso

Tocan otros módulos: que Machines y los trabajadores cosechen estos cultivos (pide versión nueva de la Lib), contratos de platos en Traders
y leer los almacenes de Furniture.
