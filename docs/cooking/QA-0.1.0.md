# QA de RPGRoll-Cooking 0.1.0

22 de diciembre de 2026. Jar de desarrollo de la rama `cooking`, con RPGRoll-Lib 1.1.16, SackResourcePack 1.1.10,
RPGRoll-Recipes 1.1.9, WorldGuard y WorldEdit. Banco en `E:\Dev\scratchpad\cooking-qa`: Paper 26.1.2 con bots
(`cooking-qa`, puerto 25761) y Paper 26.3 con cliente (`cooking-qa263`, puerto 25763).

## Bots (Paper 26.1.2)

| Caso | Resultado |
|---|---|
| Los 31 platos desde la materia prima, solo con clics en los menús | PASS, 31 de 31 |
| Dos bots recogen el mismo resultado a la vez | PASS, sale una sola vez |
| Mochila llena | PASS, lo que no cabe se queda en la estación |
| Mayúsculas, teclas de número, tirar y doble clic dentro del menú | PASS, ni entra ni sale nada |
| Romper a mitad de una tanda, y explosión con cola | PASS, vuelve lo crudo y la estación |
| Pistón y tolvas | PASS, ni la mueven ni sacan ni meten |
| Tapada con `/setblock` | FAIL al principio; corregido y PASS |
| `docker kill` a mitad de tanda | PASS, mismas cantidades y un solo modelo |
| Chunk descargado con cola, tras `/rpgcooking reload` | PASS, termina la cola |
| `/minecraft:reload` | PASS, siguen las recetas de mesa |
| Bóveda vanilla | PASS, no acepta comida y sí su llave |
| WorldGuard | PASS, un ajeno ni abre ni coloca ni gasta el ítem; un miembro sí |
| Comer | PASS, sube el hambre y devuelve el cuenco |
| Dos harinas se apilan; dos cuchillos no se juntan en la mesa | PASS |

## Carga (Paper 26.1.2)

300 molinos cocinando durante un minuto: 0,37 ms por tick de media, con límite de 1 ms. El servidor entero, 2,33 ms de media
y 3,95 ms de p95. El peor caso fue una pasada de 125 ms: las 300 habían empezado en el mismo tick y acabaron a la vez.

Con las piezas móviles, otra tanda de 300 molinos dio 0,61 ms por tick. Alternando en la misma sesión con y sin ellas, y un
jugador viéndolas todas, el servidor pasó de 5,27 a 5,97 ms de media: cuestan 0,7 ms. Las texturas animadas no cuestan nada al
servidor. El pico al acabar las 300 a la vez llegó a 339 ms en esa tanda.

## Cliente (Java 26.3)

- PASS: nueve estaciones mueven su pieza mientras cocinan, y laten llamas, brasas, agua y caldo (`arte/animaciones.gif`).

- PASS: las 15 estaciones, apagadas y encendidas (`arte/cliente-estaciones.png`).
- PASS: los 12 menús con su fondo (`arte/cliente-menus-1.png` y `arte/cliente-menus-2.png`).
- PASS: quien rechaza el paquete ve menús de cofre (`arte/cliente-sin-paquete.png`).

Los menús se abrieron desde el servidor, sin ratón. Los clics los cubren los bots.

## Fallos encontrados y corregidos

1. Una estación tapada por otro bloque (WorldEdit, `/setblock`) seguía viva hasta recargar el chunk. Ahora se retira al tocarla y
   suelta lo que tenía (`ae0347aa`).
2. La olla no se podía colocar sobre una fogata sin agacharse (`ae0347aa`). Su prueba es la del banco: no hay prueba unitaria.
3. El menú «Cocina» dejaba un botón vacío a quien no administra (`4749087d`).

## Queda anotado

- Quien rechaza el paquete ve las estaciones y los ítems en negro y morado, y en los menús todos los platos con el icono de
  una llave: `MenuSkin`, de la Lib, quita el modelo en vez de usar el de reserva. Se evita exigiendo el paquete.

## Sin probar

- El arreglo 3 dentro del juego con el paquete puesto (se vio sin él).
- Un servidor con SackResourcePack y sin publicar todavía el paquete, y uno sin SackResourcePack.
- Un aldeano bibliotecario y la comida base; comer en el cliente; varios jugadores reales.
- El equilibrio de tiempos y hambre.
- Los cultivos (tarea 13).

## Tras la revisión final

Un revisor aparte encontró siete fallos importantes y ninguno crítico. Todos tienen su prueba automática (238 en total) y, menos
el de los datos rotos, se comprobaron también en el banco:

- PASS: una carga de viento no rompe estaciones; una dinamita sí, y suelta todo una vez.
- PASS: el trigo con lore o con nombre propio no se gasta.
- PASS: al cambiar el coste de una receta y recargar, la tanda empezada termina y las demás vuelven.
- PASS: con `_heat.yml` ilegible sigue la cocina de antes; un material o una receta de mesa mal escritos salen en la lista.
- PASS: avisa de una vuelta de recetas que regala ítems, contando las del servidor. Con el contenido de fábrica no avisa de nada.
- PASS: se repitieron los casos límite, la recarga y el `docker kill`.
