# Packs «Mareas Malditas» y «Dinastía de Jade» + tesoros enterrados — diseño

Fecha: 2026-11-18. Aprobado por Sack: «Dale, me gusta, con tesoros enterrados y cofres con diseños especiales».

## Por qué

Los cinco packs actuales cubren cada uno una parte de RPGRoll: Yermo, Siete Elementos y Vanguardia traen clases,
ítems con modelo, magia, efectos y mobs; Reino No-Muerto trae misiones y mazmorra sin modelos; Arsenal Elemental,
encantamientos. Sack quiere dos packs **completos**: que un servidor instale uno y tenga una zona temática entera
(clase, equipo, enemigos, historia, mazmorra, comercio, muebles y botín) sin escribir nada. Los packs se venden en la
tienda y el repositorio es público: nombres, modelos y textos propios, sin marcas.

## Objetivos

- Dos packs en `RPGRoll/packs/`: `mareas-malditas` (piratas y abismo marino, niveles 15-35) y `dinastia-de-jade`
  (artes marciales y mitología oriental, niveles 40-60). Encajan entre los rangos de los packs actuales.
- Cada uno toca todos los módulos que tienen sentido (tabla abajo), con modelo 3D para todo lo que se ve.
- **Tesoros enterrados**: mapas que llevan a un punto del mundo; al cavar aparece un cofre con modelo propio,
  guardianes y botín. Es código nuevo en RPGRoll-Crates y lo usa cualquier pack.
- **Cofres con diseño**: los cofres de tesoro tienen modelo propio, y cada pack trae cofres decorativos con almacén
  (muebles de RPGRoll-Furniture).

## No objetivos

- Publicar en la tienda, crear la ficha o desplegar en producción (se pregunta aparte, como siempre).
- Estructuras nuevas generadas en el mundo (barcos hundidos, templos): la mazmorra usa el sistema de Dungeons.
- Cambiar los packs existentes.

## Anti-objetivos

- Que algo del pack sobrescriba contenido del servidor: todos los ids llevan prefijo (`mareas_`, `jade_`).
- Mapas que se puedan granjear sin fin (cada mapa da un tesoro y se gasta) o tesoros que rompan protecciones.
- Que un ítem salga como su material vanilla porque falta un modelo.

## Contenido de cada pack

| Módulo | Mareas Malditas | Dinastía de Jade |
|---|---|---|
| RPGRoll | Raza Tritón; clases Bucanero (pistolas y sable) y Brujo de las Mareas; 2 rasgos; trabajo Buzo | Raza Kitsune; clases Monje del Puño de Jade y Espadachín del Loto; 2 rasgos; trabajo Alquimista de té |
| Items (modelo 3D Java + Bedrock) | ~20: pistola de chispa, trabuco, sable, garfio, ancla, tridente; armadura Capitán (4 piezas puestas); 4 consumibles; 3 materiales; reliquia | ~20: dao, lanza de media luna, abanico de guerra, guantes de jade, arco; armadura Guardián Imperial (4 piezas puestas); 4 consumibles; 3 materiales; reliquia |
| Magic | Escuela Abismo, 4 hechizos, catalizador (caracola) | Escuela Qi, 4 hechizos, catalizador (pergamino) |
| Enchantments | 3 propios | 3 propios |
| FX | Efectos de hechizos, disparos e impactos | Ídem |
| Mobs (FMM) | 4 criaturas, minijefe, jefe (Kraken Ancestral) | 4 criaturas, minijefe, jefe (Dragón de Jade) |
| Quests + NPCs | Historia de 5 misiones, 3 diarias, 3 NPCs | Ídem |
| Dungeons + Traps | Gruta del Naufragio, con trampas propias | Templo de los Nueve Sellos, con trampas propias |
| Crafting | Estación «Astillero» y sus recetas | Estación «Forja de Jade» y sus recetas |
| Economy | Sección de la tienda del servidor | Ídem |
| Crates | Caja temática y llave | Ídem |
| Furniture | ~6 muebles, 2 de ellos cofres con almacén | Ídem |
| Tesoros | 2 tesoros (Cofre del Capitán, Arcón de Coral) | 2 tesoros (Arca Lacada, Relicario del Dragón) |
| Extra | Fishing: especies, cebo y caña | Ranching: una raza de animal |

Los mapas del tesoro salen del botín de mobs y jefes, de la pesca (Mareas), de las recompensas de misiones, de la
caja temática y de la tienda.

## Tesoros enterrados (RPGRoll-Crates)

**Enfoques considerados.**
1. *Tesoros en RPGRoll-Crates* (elegido): Crates ya tiene botín con pesos, acciones (DROP, MONEY, XP, MOB,
   COMMAND...), anuncios y lucky blocks. Un pack solo añade `RPGRoll-Crates/treasures/*.yml`.
2. *Tablas de botín vanilla por datapack*: sin cofre con diseño ni guardianes, y no se instala como carpeta de plugin.
3. *Estructuras de Dungeons*: pesado para algo que debe salir en cualquier parte y muchas veces.

**Cómo funciona.**
- Un tesoro se define en `treasures/<id>.yml`: el ítem del mapa (material, modelo, nombre), dónde puede caer
  (mundos, biomas, distancia mínima y máxima desde donde se lee, profundidad), el cofre (modelo, filas, título,
  guardianes) y el botín (tiradas, entradas con peso; admite ítems de RPGRoll-Items) y acciones extra.
- Clic derecho con el mapa la primera vez: se elige un punto válido (bioma correcto, en tierra o fondo poco
  profundo) y se guarda en el propio mapa. Con el mapa en la mano, la barra de acción dice distancia y dirección;
  a pocos bloques, partículas marcan la «X» en la superficie.
- Al cavar hasta el bloque del tesoro aparece el cofre (un `ItemDisplay` con el modelo sobre un bloque sólido
  invisible), con sonido y, si los tiene, sus guardianes. El mapa se gasta. Al abrirlo se tira el botín; al
  cerrarlo, lo que quede cae al suelo y el cofre desaparece. Sobrevive a un reinicio.
- Respeta protecciones: si el jugador no puede romper ese bloque, no sale nada. Comandos de admin para dar mapas
  y listar tesoros. Textos en es/en/pt_BR.

## Cofres con diseño

- Tesoros: cada uno con su modelo (Cofre del Capitán, Arcón de Coral, Arca Lacada, Relicario del Dragón).
- Muebles: en cada pack, dos cofres con almacén (`storage`) y modelo (p. ej. baúl de barco y barril de ron;
  cofre lacado y gabinete de té), fabricables en el carpintero.

## Modelos

Se generan por código con el sistema actual: `sackito-network/infra/packs/construir_packs.py` gana `mareas.py`
y `jade.py` (ítems, armaduras, muebles, cofres) y sus criaturas en `criaturas_packs.py`. Salen el pack de Java,
el `.mcpack` y mapeos de Geyser, y los modelos de FreeMinecraftModels, más hojas de contacto para revisarlos.

## Restricciones

- Ids con prefijo del pack; el pack solo lleva carpetas de plugins (lo exige el instalador).
- Compilar jars solo con permiso de Sack; nada a producción sin permiso.
- `ContentPacksParseTest` debe pasar con los dos packs; tests JUnit para el código de tesoros.
- Requiere RPGRoll-Crates con tesoros (1.1.10 o la que toque); el `LEEME.md` lo dice.

## Queda a criterio de quien lo construye

Nombres finales de ítems, hechizos y mobs; números de balance dentro del rango de nivel; las recetas exactas;
las misiones concretas de la historia.
