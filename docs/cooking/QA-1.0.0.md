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

## Rendimiento (30 de diciembre, en el banco)

Tick medio del servidor con un jugador delante. La mitad de las máquinas eran cocinas y la otra mitad molinos, todas trabajando; los invernaderos,
de 9x9 y cerrados, con 80 tomates cada uno.

| Carga | Antes | Después | Peor tick |
|---|---|---|---|
| 200 máquinas | 4,3 ms | 4,5 ms | 50 ms, uno |
| y además 20 invernaderos (1600 plantas) | 4,5 ms | 4,7 ms | 32 ms |
| 1000 máquinas | 2,5 ms | 5,1 ms | 22 ms |
| y además 100 invernaderos (8000 plantas) | 5,1 ms | 4,2 ms | 60 ms; dos de más de 50 ms en 20 s |

Cada par de filas es un arranque distinto.

8000 plantas al aire libre (tomate, fresa, maíz y repollo), con 3,1 ms de partida:

| Momento | Tick medio | Peor tick |
|---|---|---|
| Maduran todas de golpe | 2,9 ms | 13 ms |
| Se cosechan de 100 en 100 por tick, por donde lo hacen la Granja y el granjero | 12,1 ms | 30 ms |

Se cosecharon las 8000 y todas quedaron plantadas.

## En main, con el cliente (30 de diciembre)

- La Granja de Machines cosechó tomate, fresa y maíz a su cofre y los dejó plantados.
- El granjero de Workers cosechó tomate y maíz. Con lluvia o de noche no trabaja, como con los cultivos del juego.
- Los tableros de Traders se abren, pero ese día no salió ningún encargo de Cooking: se sortean dos diarios por tablero.
  Calculado con el código y el `contracts.yml` de main: sale al menos uno cada día del 31 de diciembre al 10 de enero.

## MySQL de Oracle 8.4.13, con los ajustes de fábrica (30 de diciembre)

| Prueba | Resultado |
|---|---|
| Crear las tablas | PASS |
| Niveles, maestría, especialidad y recetas aprendidas | PASS |
| Restaurante: carta, cobro, cancelar, servir y pagar al dueño | PASS |
| Concurso: abrir, entregar, empate y premio pendiente | PASS |
| Experiencia de cocinera de la cocina industrial | PASS |
| Todo ello, salvo esa experiencia, tras cortar el servidor de golpe | PASS, el premio se cobra una vez |
| Reiniciar MySQL con el servidor en marcha | PASS, se reconecta sola |

Si alguien entra justo cuando MySQL se cae, está hasta un minuto sin perfil y no puede aprender recetas; lo que cocine queda en espera y se suma
después (visto en el código, no en el juego).

## Leche por conducto (30 de diciembre)

De un tanque básico a la cocina industrial por un conducto de fluidos: PASS, llegan los 1000 mB.

## Sin comprobar

- Un encargo de Cooking aceptado y entregado en main.
