# QA de RPGRoll Cooking 0.3.0: nutrición, variedad y efectos

Fecha: 2026-12-23. Bancos con Docker: Paper 26.1.2 (bots) y Paper 26.3 (cliente de Java), sobre los mundos de la 0.2.0. Jar de
desarrollo. Pruebas automáticas del módulo: todas en verde.

## Bots (Paper 26.1.2)

| Caso | Resultado |
|---|---|
| Actualizar desde la 0.2.0 con sus mundos | PASS, crea `nutrition.yml` y `effects.yml`, 86 recetas y 14 cultivos, sin errores |
| Comer los 31 platos | PASS, cada uno sube alguna barra y queda en el historial y la colección |
| Comida cancelada por otro plugin, y soltada a medias | PASS, no cuenta |
| Beber sin hambre | PASS |
| Un efecto de comida sustituye al anterior; la leche los quita | PASS |
| Morir | PASS, quita el efecto y conserva las barras y los corazones |
| Cambiar de mundo con dieta excelente | PASS, sigue en 5 % |
| Diez salidas y entradas con cuatro medios corazones extra | PASS, 24 de 24 de vida en las diez |
| Entrar herido | PASS, no cura |
| Correr y saltar | PASS, bajan las cinco barras por igual; quieto no bajan |
| `docker kill` justo tras comer | PASS, vuelve entero: ni el plato ni la comida contaron |
| `/rpgcooking reload` con el jugador dentro | PASS, cambian los corazones y conserva las barras |
| `nutrition.yml` ilegible | PASS, sigue lo de antes y lo dice |
| `/rpgcooking resetnutrition` | PASS |
| Menús: mayúsculas, clic derecho, número, tirar y doble clic | PASS, no sale ningún ítem |

Con RPGRoll-Extras 1.1.13 y RPGRoll-Effects 1.1.9:

| Caso | Resultado |
|---|---|
| Limonada | PASS, +30 de sed y +20 de stamina, una sola vez |
| Cubo de leche | PASS, la sed solo la suma Extras |
| Plato con un efecto de RPGRoll-Effects | PASS; con uno que no existe, el plato alimenta igual y no hay errores |

## Carga (Paper 26.1.2, 50 bots)

| | Tiempo |
|---|---|
| Repaso de cada segundo, los 50 | de 0,03 a 0,10 ms |
| Cansancio de los 50 en un mismo tick | de 0,005 a 0,014 ms |
| Media por tick | de 0,006 a 0,019 ms (límite: 0,2 ms) |

Es el coste medido directamente. La comparación de la duración del tick con la nutrición y sin ella no sirve de prueba: dio
25,3 ms con ella y 26,7 ms sin ella, y la variación entre medidas iguales fue de hasta 6 ms.

## Cliente (Java 26.3)

- PASS: menú principal con cinco botones, nutrición con barras vacías, medias y llenas, historial, colección y la receta
  (`arte/cliente-nutricion.png`). Los menús se abrieron y pulsaron desde el servidor.
- PASS: aviso de plato nuevo, aviso de efecto con su tiempo y el medio corazón extra (`arte/cliente-nutricion-avisos.png`).

## Sin comprobar

- Correr de verdad con el teclado: el servidor no ve esprintar a los bots, así que su cansancio fue el de los saltos.
- Comer con el botón derecho en el cliente 26.3: el aviso se probó lanzando el evento desde el servidor. Con bots 26.1.2 sí se comió.
- El equilibrio de las cifras en una partida larga.
