# RPGRoll-Cooking 0.7.0: cocina conectada, restaurantes y concursos

> **Para quien lo ejecute:** se hace en esta sesión, tarea a tarea (superpowers:executing-plans). Las casillas `- [ ]` marcan el avance.

**Objetivo:** que las estaciones que se tocan trabajen como una cocina, que «Preparar todo» encargue una cadena entera, y que se
pueda vender comida en un restaurante y competir en concursos.

**Arquitectura:** tres bloques nuevos (despensa, encimera y mesa de restaurante) son `StationKind` sin recetas y se guardan como las
demás estaciones, en el chunk. El pedido en cadena vive en la despensa desde la que se hizo, con sus ingredientes ya sacados: así no hay
reserva que dos pedidos puedan repetirse. Restaurantes, sus pedidos y los concursos van en la base de datos que ya usan los cocineros.

**Tecnología:** Java 25, Paper 26.1.1, RPGRoll-Lib 1.1.21, SQLite/MariaDB, Vault opcional, Pillow para el arte.

**Diseño:** `docs/superpowers/specs/2026-12-21-cooking-design.md`, §9, §11, §12 y §14.

## Restricciones

- Ningún cambio en otro módulo. Los muebles de Furniture en la cocina quedan fuera: piden un gancho allí, con permiso aparte.
- `DishCookedEvent` y `CropHarvestedEvent`, para Traders y Quests, van con las integraciones de la 0.8.0.
- Todo se hace con clics; nada pide Mayús ni escribir en el chat. Todo menú lleva fondo dibujado. Textos en es, en y pt_BR.
- `Protection` manda siempre, además del acceso de la despensa. Un pedido en cadena no cruza a lo que su dueño no puede tocar.
- Sin Vault no se cobra: los platos salen gratis y los menús no enseñan precio.
- Lo escrito por la 0.6.0 se lee igual (códec de estación 1 y 2; esquema de la base con un paso más).

## Decisiones

| Tema | Decisión |
|---|---|
| Red | Estaciones que se tocan por una cara, hasta 64, contando desde la que se mira. Se calcula al preguntar: no hay caché que se quede vieja |
| Despensa | 27 pilas de lo que usa la cocina (comida, ingredientes, combustible, recipientes y utensilios). Acceso: dueño, confianza o pública; de fábrica, dueño |
| De dónde se saca | Primero la mochila, después las despensas con acceso y los refrigeradores. Vale en cualquier estación de la red, no solo en la mesa |
| Libro | Cuenta también la cocina que se tenga a menos de 6 bloques |
| Romper la despensa | Solo quien tiene acceso. Suelta lo guardado y lo que retenían sus pedidos |
| Cadena: reserva | Al encargar se saca todo lo crudo, tanda por tanda y ya asignado. Si algo falta, no se encarga |
| Cadena: reparto | Cada tanda va a la estación libre de su tipo con menos cola, dos por estación como mucho para dejar sitio a los demás |
| Cadena: resultado | Lo que sale vuelve al pedido, no a la estación. Al acabar pasa a la despensa; si no cabe, espera |
| Cadena: agua, leche, fuego y utensilio | Agua, si hay fregadero en la cocina. Leche, combustible y utensilio, de las despensas, cuando hacen falta |
| Cadena: cancelar | Vuelve lo no gastado. La tanda en marcha acaba en su estación |
| Cadena: receta cambiada al recargar | El pedido se cancela solo |
| Restaurante | Uno por despensa. Lo gestiona quien es dueño de ella o está en su lista de confianza; cobra el dueño |
| Mesa | Se enlaza sola con el restaurante del mismo dueño más cercano, a 48 bloques como mucho |
| Entrega | En cuanto la despensa del restaurante tiene el plato y el cliente está en el local con sitio en la mochila. Entonces se paga |
| Caducidad | 30 minutos (config). Se devuelve también si el cliente cancela, o si el restaurante o el plato se quitan |
| Dinero | Cada pedido se cierra con un `DELETE` que dice si borró: se paga o se devuelve una sola vez aunque algo se repita |
| Concurso | Uno a la vez. Cada jugador entrega un plato de su mochila, que se queda; puede cambiarlo por otro de más calidad |
| Premios | Órdenes de consola por puesto en `config.yml`; a quien no está se le dan al entrar |

## Revisión: lo que más puede fallar

1. Se apaga el servidor a mitad de una cadena: al volver sigue, sin duplicar ni perder. (Tarea A3)
2. La despensa está en un chunk descargado cuando una tanda acaba: la estación espera. (A3)
3. Rompen una estación con una tanda de la cadena: vuelve al pedido y se reparte otra vez. (A3)
4. Dos clientes piden el último plato: uno lo recibe y el otro espera, sin cobrar dos veces. (B2)
5. La base falla al guardar un pedido pagado: el dinero vuelve en el acto. (B2)

## Parte A: cocina conectada

### A1. Bloques nuevos y despensa

**Archivos:** `model/StationKind`, `station/{StationState,StationCodec,StationLogic,StationService,StationListener,StationMotion,Store}`,
`gui/{PantryMenu,TrustMenu}`, `registry/ContentParser`, `tools/cooking/{contenido,estaciones}.py`; pruebas `StationCodecTest`, `PantryTest`.

**Produce:** `StationKind.PANTRY|COUNTER|TABLE`, `kind.slots()`, `kind.cooks()`; `StationState.access()/trusted()`,
`StationService.opens(Player, Station)` (acceso), `store(Player, Station, slot)`.

- [ ] Códec 3 con acceso, confianza y pedidos; las muestras 1 y 2 se siguen leyendo.
- [ ] Guardar y sacar con un clic; lo que no es de cocina no entra; quien no tiene acceso ni abre ni rompe.
- [ ] La encimera y la mesa de restaurante sirven de mesa para los platos.

### A2. Red y existencias

**Archivos:** `station/{KitchenNetwork,Larder}`, `StationService.enqueue|guess`, `gui/CookingServices`; prueba `KitchenNetworkTest`.

**Produce:** `StationService.connected(Station): List<Station>`, `near(Player): Optional<Station>`, `stock(Player, Station): Map<ItemRef,Integer>`.

- [ ] En diagonal no se tocan; el límite es 64; una despensa ajena no cuenta.
- [ ] Encargar saca primero de la mochila y después de las despensas y los refrigeradores.

### A3. Pedido en cadena

**Archivos:** `plan/CookPlan` (`Step.uses`, `taken`), `station/{Chain,ChainService,Ticket}`, `StationLogic` (`Env.deliver`); pruebas `CookPlanTest`, `ChainServiceTest`.

**Produce:** `ChainService.plan(...)`, `start(Player, Station pantry, Recipe, amount): Result`, `cancel(Player, Station, UUID)`, `tick()`.

- [ ] Con cada plato del juego: lo asignado a cada tanda paga justo su receta y suma lo sacado.
- [ ] Una cadena entera, un reinicio en cada paso, un chunk descargado, una estación rota, cancelar y no tener sitio.

### A4. Menús

`KitchenMenu`, `ChainMenu`, `PickMenu`; botones en el menú principal, en la receta y en la despensa; `/rpgcooking kitchen`.

## Parte B: restaurantes

### B1. Tablas y almacén

`restaurant/{Restaurant,Order,RestaurantStore,SqlRestaurantStore}`; un paso nuevo en el esquema, compartido en `chef/SqlChefStore.SCHEMA`.

### B2. Servicio

`restaurant/{RestaurantService,Money}`: abrir, poner precio, pedir, entregar, caducar, cancelar y quitar. Prueba con un reloj y un
monedero de mentira que nunca acaba con más ni menos dinero del que empezó.

### B3. Menús

`RestaurantMenu` (gestión), `CardMenu` (carta), `OrderMenu` (pedido) y `PriceMenu`.

## Parte C: concursos

`contest/{Contest,Entry,ContestStore,SqlContestStore,ContestService}` y `ContestMenu`, `ContestNewMenu`: crear, entregar, clasificar, cerrar y
premiar. El orden es calidad y, a igualdad, quien entregó antes.

## Parte D: arte, textos y cierre

- [ ] Modelos de la despensa, la encimera y la mesa; once fondos; `MenuArtTest` y `LangKeysTest` al día.
- [ ] Versión 0.7.0, esquema de VS Code, `docs/cooking/QA-0.7.0.md`.
- [ ] Bots en 26.1.2 (cadena, reinicio, corte brusco, dos jugadores, restaurante con dinero, concurso) y cliente en 26.3.
- [ ] Suite de todos los módulos, unir `main` y subir con avance rápido.
