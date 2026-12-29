# Cómo se verán los cultivos: prueba de las dos técnicas

22 de diciembre de 2026. Paper 26.3 y cliente Java 26.3, con un jugador mirando todo el campo desde el aire. Dos vueltas en
orden distinto, 15 segundos por medida. En cada tramo se comprobó que todas las plantas seguían intactas y que no había
entidades de más. El código está fuera del repositorio, en `E:\Dev\scratchpad\cooking-cultivos`.

**Elección: estados de bloque**, sobre el hilo (`tripwire`). El `ItemDisplay` no cumple con 5000 plantas.

| Plantas | Técnica | Servidor, media por tick (dos vueltas) | FPS (dos vueltas) |
|---|---|---|---|
| 0 | — | 1,39 · 1,02 ms | 1944 · 1876 |
| 1000 | Trigo | 1,16 · 0,85 ms | 1635 · 1674 |
| 1000 | Estado de bloque | 1,00 · 0,86 ms | 1708 · 1709 |
| 1000 | ItemDisplay | 2,08 · 2,06 ms | 298 · 282 |
| 5000 | Trigo | 1,12 · 0,67 ms | 1234 · 1300 |
| 5000 | Estado de bloque | 1,25 · 0,71 ms | 1106 · 1296 |
| 5000 | ItemDisplay | 10,73 · 6,76 ms | 56 · 62 |

Criterio de §5.1 con 5000 plantas:

- **Estado de bloque: cumple.** No suma carga medible al servidor. Pierde un 5 % de FPS frente a trigo de media: 10,4 % en
  una vuelta y 0,3 % en la otra.
- **ItemDisplay: no cumple.** Suma entre 5,7 y 9,3 ms por tick y pierde el 95 % de los FPS. Con 1000 plantas ya pierde el 82 %.

![Trigo, trigo, estados y displays](arte/cultivos-prueba.png)

## Lo que condiciona la 0.2.0

- **Hace falta un ajuste de Paper:** `block-updates.disable-tripwire-updates: true` en `config/paper-global.yml`. Con él, poner
  o quitar bloques al lado, quitar el suelo o pasar por encima no cambia la planta. Sin él, en la primera pasada los estados se
  estropearon, aunque allí también había ítems sueltos pisándolos. El plugin debe avisar si está apagado.
- **Ese ajuste puede afectar a las trampas de hilo.** Lo advierte la documentación de ItemsAdder; no está probado aquí.
- **No caben los 37 cultivos.** El hilo tiene 128 estados: 64 dibujos si no se cuenta `powered`. Los 14 cultivos de la primera
  tanda piden 70 con 5 etapas cada uno, así que varios compartirán brote. El catálogo entero pide 185: harán falta más bloques.
- **Otros bloques sin choque, por probar:** caña (16 estados), enredaderas retorcidas (26), lloronas (26) y de cueva (52). Las
  enredaderas se trepan y todos necesitan apoyo.
- **Choca con otros plugins:** Nexo e ItemsAdder también usan el hilo. No pueden repartirse los mismos estados. El bloque
  musical queda para las menas de Items, y además es un cubo sólido.
- **El ItemDisplay queda como reserva** para pocas plantas, como macetas o árboles, y no como opción general.

## Límites de la prueba

Una sola PC (RX 6600), con otros bancos de pruebas abiertos. No se midieron varios jugadores ni el guardado. La primera pasada
se descartó: el trigo saltó por falta de tierra labrada y los ítems sueltos ensuciaron las cifras.

Fuentes: [bloques de Nexo](https://docs.nexomc.com/mechanics/custom-block-mechanics),
[ItemsAdder](https://itemsadder.devs.beer/faq/glitched-blocks),
[ajustes de Paper](https://docs.papermc.io/paper/reference/global-configuration/).

## El hilo se repara sin ajustes (2026-12-22)

Paper 26.3 con `disable-tripwire-updates: false`, 50 hilos juntos con `disarmed=true`. El plugin de prueba cancela
`EntityInsideBlockEvent` y repone el estado un tick después de `BlockPhysicsEvent`.

| Caso | Plantas intactas |
|---|---|
| Piedra puesta al lado y encima, y luego quitada | 50 de 50 |
| Una vecina quitada | 49 de 49 |
| Un cerdo y un ítem encima | 49 de 49 |
| Un pistón que empuja hasta la celda de al lado | 49 de 49 |
| Una trampa de hilo con sus ganchos a dos bloques | 49 de 49, y la trampa dispara |

Decisión: la 0.2.0 no pide ningún ajuste de Paper. Un pistón que empuja la propia planta se prueba en el banco de la 0.2.0.

## Segundo bloque: la alfombra de musgo pálido (2026-12-28)

Al hilo le quedaban 6 estados y hacían falta más. `pale_moss_carpet[bottom=false]` con al menos un lado `tall` da otros 65, que el
juego nunca genera, sin choque. Un cambio de vecino siempre intenta romperla, y `BlockDestroyEvent` se puede cancelar. Arde, así que
`BlockBurnEvent` la trata como a cualquier planta. Con los dos bloques hay 129 dibujos y se usan 128. Resultados en
[QA-0.5.0.md](QA-0.5.0.md).
