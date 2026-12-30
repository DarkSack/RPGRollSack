# QA de RPGRoll Cooking 1.0.1

Arreglos de la auditoría del 2026-12-30. RPGRoll-Cooking-Industrial sigue en la 1.0.0.

| Fallo | Arreglo | Prueba |
|---|---|---|
| Con un cajón y su controlador pegados a la cocina, los ingredientes contaban dos veces y se entregaban de más | Solo se usa lo que el almacén da de verdad; si da menos, se vuelve a calcular sin él | `aDrawerAndItsControllerAreNotTwice` |
| El nombre de un restaurante podía llevar un clic que ejecuta una orden | Se enseña como texto sin formato en el aviso y en los dos menús | `theNameIsPlainText` (el aviso) |
| Un plato entregado mientras el concurso se cerraba se gastaba sin puesto | No se admiten entregas mientras se cierra | `nobodyEntersWhileItCloses` |
| Descargar un mundo dejaba apuntados sus chunks sin estaciones | Se olvidan con el mundo | `worldUnloadedWithoutStations` |
| La lista de confianza enseñaba a los jugadores ocultos | Solo salen los que el dueño puede ver | `theOwnerChoosesWhoEnters` |

Suite de Cooking e Industrial: 674 pruebas, 0 fallos.

## Banco (Paper 26.1.2, Utilities 1.3.0 y Storage 1.0.0)

Un cajón con 10 de trigo y su controlador, pegados a la cocina; cada tanda de harina gasta 2:

| Versión | Tandas encargadas | Quedan |
|---|---|---|
| 1.0.0 | 10 (20 de trigo) | 0 |
| 1.0.1 | 5 (10 de trigo) | 0 |

## Límites conocidos

- Con el cajón y el controlador pegados, los menús siguen enseñando la cantidad doble; al encargar solo se usa lo que hay.
- Si por eso «Preparar todo» se rechaza, lo que ya salió vuelve a su almacén. Un cajón que quedó vacío no lo admite, y entonces va a la
  mochila.

## RPGRoll-Cooking-Industrial 1.0.1

Utilities 1.3.0 añadió dos botones de pedidos (casillas 46 y 52) al menú de las máquinas; salen al instalar Storage. Los cuatro fondos de Industrial
son anteriores y no les dibujaban marco. Redibujados con `fondos()` de `cooking-industrial/art/industrial.py`; no cambia nada más. Visto en la vista
previa del dibujo, no en el cliente.
