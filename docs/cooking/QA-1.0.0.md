# QA de RPGRoll Cooking 1.0.0 y RPGRoll-Cooking-Industrial 1.0.0

Primera versión a la venta. Sin contenido nuevo: balance, arreglos y las comprobaciones que faltaban.

## Balance

`BalanceTest` recorre los platos y escribe `cooking/build/balance.csv`. Falla si un plato alimenta menos que sus mismos ingredientes pasados
por un horno normal, o si una receta que se aprende rinde menos que las básicas. Halló cinco platos cortos:

| Plato | Hambre |
|---|---|
| Costillas | 12 |
| Filete a la parrilla | 10 |
| Helado | 9 |
| Pollo asado | 8 |
| Fruta con crema | 8 |

Las máquinas de Industrial ya no dan experiencia por las preparaciones: un molino con harina subía de nivel solo. Por lo que se come siguen
dando la cuarta parte.

## Pruebas automáticas

Suite completa del repositorio: 8690 pruebas, 0 fallos.

## Bots (Paper 26.1.2, 2026-12-29)

| Caso | Resultado |
|---|---|
| Restaurante sobre MariaDB 11.8: carta, cobro, cancelar, cocinar desde el pedido, servir y pagar al dueño | PASS |
| Concurso sobre MariaDB: abrir, entregar, empate, y premio pendiente tras cortar el servidor | PASS, se cobra una vez |
| Experiencia de cocinera de las máquinas sobre MariaDB | PASS |
| Una medida de leche del depósito | PASS, gasta 333 de 1000 mB: tres por cubo |
| Fabricar las cuatro máquinas en las mesas básica e industrial de Utilities | PASS |
| Energía de un banco de baterías a la cocina por cable | PASS |
| Agua de un tanque a la cocina por conducto de Transport | PASS, con la cara del tanque en Salida |

## Venta (2026-12-29)

- A la venta a 14.99 USD / 299.99 MXN. Industrial es gratis: la clave de Cooking lo cubre y lo descarga. En la tienda está oculto, porque no
  hay compra de 0.
- Jars de venta desde el commit `066be154`. Sin clave, los dos se desactivan y dicen en qué archivo va.
- Licencia de prueba de los dos, anulada al acabar: PASS. Los dos salen en la lista del comprador, se descargan idénticos, se activan y
  cocinan; un módulo que no cubre se rechaza. Anulada, ni se descargan ni arrancan.
- Con ellas: Lib 1.1.22, Utilities 1.2.1, Machines 1.1.18, Workers 1.1.16 y Traders 1.0.3.
- Capturas hechas con el cliente 26.3 en el banco.

## Sin comprobar


- MySQL de Oracle: se probó con MariaDB.
- Rendimiento con muchas máquinas de Industrial a la vez, o con muchos invernaderos.
- Leche por conducto: va por el mismo camino que el agua.
