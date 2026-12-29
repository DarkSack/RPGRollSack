# RPGRoll-Cooking 0.8.0: agricultura avanzada e integraciones

> **Para quien lo ejecute:** se hace en esta sesión, tarea a tarea (superpowers:executing-plans). Las casillas `- [ ]` marcan el avance.

**Objetivo:** macetas, enrejados, invernadero, cruces y estaciones del año para los cultivos, y dos eventos para que otros plugins sepan
qué se cocina y qué se cosecha.

**Arquitectura:** maceta, enrejado e invernadero son `StationKind` sin recetas, como la despensa y la encimera: se guardan, protegen y
dibujan igual. Los cultivos los ven por `CropService.Ground`, que ya responde por el clima, el agua y la luz. Seasons se toca desde una
sola clase puente.

**Diseño:** `docs/superpowers/specs/2026-12-21-cooking-design.md`, §5.4, §5.6, §12 y §13.

## Restricciones

- (Permiso de Sack el 2026-12-29: hecho en la 0.8.1.) Ningún cambio en otro módulo ni en la Lib. `CropAdapter` (§5.6) pide una Lib nueva y solo sirve con Machines y Workers leyéndolo;
  los contratos de Traders y los muebles en la cocina piden un gancho allí. Los tres quedan fuera hasta que Sack los apruebe.
- Lo plantado con la 0.7.0 se lee igual, y la 0.7.0 lee lo que escriba esta (salvo las estaciones nuevas).
- Todo menú lleva fondo dibujado; textos en es, en y pt_BR; todo se hace con clics.
- Ranching ya vale: su calidad se lee desde la 0.6.0. Aquí solo se comprueba que su leche, huevo y carne entran en las recetas.

## Decisiones

| Tema | Decisión |
|---|---|
| Interruptores | `crops.advanced.{planters, trellises, greenhouse, crosses, seasons}`. De fábrica: sí, sí, sí, no, no |
| Maceta | Bloque para plantar encima lo que va en tierra labrada o en tierra, menos árboles. Siempre húmeda; su tierra se gasta y se abona como cualquiera. Apagada, no se planta en ella; lo ya plantado sigue |
| Enrejado | Bloque al lado de la planta (cuatro lados). Las trepadoras (`climbs: true`: uva, frijol, pepino, tomate, vainilla, pimienta) crecen ×1,25 y dan una más |
| Cocina conectada | Ni maceta, ni enrejado, ni invernadero cuentan como cocina ni la unen |
| Invernadero | Controlador dentro de un recinto cerrado de hasta 9×9×6 por dentro. Paredes de cualquier bloque macizo, cristal, panel o puerta; techo de cristal entero, y la mitad de las paredes también. Dentro, todo clima vale como el suyo y no cuentan las estaciones del año |
| Cuándo se mira | Cada 5 segundos como mucho y al abrir su menú: así vale también para pistones, explosiones y WorldEdit |
| Crecer sin estar | La planta guarda si estaba a cubierto la última vez que se miró, y eso cuenta por el tiempo que pasó descargada |
| Cruces | `crops/_crosses.yml`. Al cosechar a mano una planta con otra madura al lado, una probabilidad de soltar la semilla cruzada |
| Estaciones | Invierno: ×0,5, salvo lo que gusta del frío. Verano: ×1,25 a lo que gusta del calor y no del frío. Primavera y otoño: ×1 |
| Eventos | `cooking.event.DishCookedEvent` y `CropHarvestedEvent`, después del hecho y sin poder cancelarlos |

## Revisión: lo que más puede fallar

1. Rompen la maceta con la planta puesta: cae la planta con lo suyo, una vez. (A1)
2. El invernadero cruza dos chunks y solo uno está cargado: no carga el otro y no pierde lo crecido fuera. (B1)
3. Un hueco en el techo: el menú dice dónde está. (B1)
4. Un cruce mal escrito en el YAML: se avisa y se ignora solo ese. (C1)
5. Seasons sin instalar o en un mundo sin estaciones: todo a ×1. (C2)

## Tareas

- [x] **A1. Maceta y enrejado.** `StationKind.{PLANTER,TRELLIS,GREENHOUSE}` con `Group.GARDEN`; `Ground.planter/trellis`; `Crop.climbs`;
  `CropLogic`; `StationListener` deja pasar el clic. Pruebas: `CropServiceTest`, `CropLogicTest`, `ConnectedKitchenTest`.
- [x] **B1. Invernadero.** `crop/Greenhouse` (recorrido puro) y `crop/Greenhouses` (caché); `Plant.sheltered` en el códec. Pruebas:
  `GreenhouseTest`, `CropCodecTest`, `CropServiceTest`.
- [x] **C1. Cruces.** `crop/Cross`, `ContentParser`, `crops/_crosses.yml`. Pruebas: `CropServiceTest`, contenido.
- [x] **C2. Estaciones del año.** `crop/Season`, `integration/SeasonsBridge`.
- [x] **D1. Eventos.** Los dos, con prueba de que salen una vez.
- [x] **E1. Menús y textos.** `GreenhouseMenu`; ficha de planta y de cultivo; libro.
- [x] **E2. Arte.** Tres bloques, sus iconos y el fondo del invernadero.
- [x] **F1. Cierre.** Bancos 26.1.2 y 26.3, cliente, `QA-0.8.0.md`, suite completa y subida.
