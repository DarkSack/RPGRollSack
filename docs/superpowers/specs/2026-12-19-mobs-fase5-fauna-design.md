# Mobs, fase 5: fauna y criaturas originales

Parte de `2026-12-13-mobs-vanilla-overhaul-design.md` (§4.6). Estado: **aprobada por Sack el 2026-12-19**.

## Por qué

Hasta la 1.4.0 solo cambian los hostiles: de día, el mundo sigue siendo el vanilla. Esta fase le pone animales propios a
cada región y añade criaturas que no existen en Minecraft, con una función (caza, peligro, ambiente).

**Sería un fracaso** si rompe una granja, si llena el mundo de animales que no desaparecen, si quita sitio a los hostiles o
si un animal con modelo deja de poder ordeñarse, esquilarse, criarse o atarse.

## Dos entregas

| Versión | Qué | Primero, tres piloto |
|---|---|---|
| 1.5.0 | Motor de fauna y 21 variantes de animales vanilla | vaca de las cumbres, carnero montés, urogallo |
| 1.6.0 | Motor de originales y 20 criaturas | ciervo, cocodrilo, búho |

Como en el camuflaje: los tres piloto con modelo, banco y cliente, y después el resto. Cada entrega se publica por separado.

## Cómo

| Enfoque | A favor | En contra |
|---|---|---|
| **A. La capa de variantes de siempre, con modelo de FreeMinecraftModels (elegido)** | Mismo YAML, mismos modelos por script, topes y bestiario ya hechos; silueta libre | FMM esconde al animal: hay que rehacer los clics |
| B. Variantes nativas de Minecraft (`cow_variant`, `pig_variant`…) | Clics, crías y animaciones salen gratis; coste cero | Solo seis especies y con la forma vanilla; pide datapack y reinicio, descartado en §3 |
| C. Originales con el motor de `mobs/` (lo que decía §4.1) | Objetivos de IA, fases | Solo sustituye apariciones naturales y no tiene topes |

**Cambio sobre lo aprobado en diciembre:** las originales van también por la capa de variantes, no por `mobs/`. Tienen ya
topes, condiciones, habilidades, botín y modelo, y la IA la pone la criatura vanilla de base. El motor de `mobs/` queda para
mutantes y jefes.

## Entrega 1.5.0: fauna

### Motor

1. **Clics.** FMM avisa con `ModeledEntityInteractEvent`. Con él, Mobs hace lo que haría el juego: ordeñar (vaca, champivaca,
   cabra), cuenco de champiñones, esquilar, dar de comer para criar o crecer, atar y soltar la correa, etiqueta con nombre y
   tinte. Lanza el evento de Bukkit que exista, para que las protecciones puedan impedirlo. Los animales de Ranching se
   dejan a Ranching, que ya tiene su puente.
   Una oveja con modelo teñida da lana de ese color, pero el modelo no cambia; esquilada, se ve sin lana.
2. **Crías.** Heredan la variante de uno de los padres al 50 %; `inherit: false` lo apaga. El modelo se dibuja a mitad de
   tamaño y crece al hacerse adulto.
3. **Ranching manda.** Un animal con la marca `rpgrollranching:tracked` no recibe variante, y si ya la tenía la pierde al
   marcarse. Se lee del PDC, sin dependencia. Clave `protect-ranching` en `vanilla-entities.yml`; si falta, es `true`.
4. **Manadas enteras.** Con `spawn.roll: herd` (por defecto en fauna) el sorteo depende de la zona de 2×2 chunks y no del
   animal: o toda la manada es de la variante o ninguna. `each` vuelve al sorteo por animal.
5. **Topes aparte.** Los animales no desaparecen, así que no pueden gastar los topes de los hostiles. `performance.yml` gana
   `fauna:` con los mismos límites: 8 por chunk, 24 por jugador, 120 por familia, 400 por mundo y 8 modelos por jugador.
   Qué es fauna lo dice la categoría de aparición del juego (todo lo que no es `MONSTER`).
6. **Mecánicas apagadas.** Una variante puede escribir `stats`, `skills` y `food` (con qué se cría), pero en un animal vanilla
   no hacen nada hasta encenderlos en `config.yml`:

   ```yaml
   overhaul:
     fauna:
       replace: true      # al actualizar se escribe false, como replace-vanilla
       stats: false       # vida, velocidad, daño
       skills: false      # habilidades y rasgos
       food: false        # comida de cría propia
   ```

   De fábrica, una vaca con variante cambia el aspecto y suelta, además de lo suyo, un botín pequeño.

### Las 21

Aparecen con `[NATURAL, CHUNK_GEN]`. Los nombres van en `lang/` (es, en, pt).

| id | Nombre | Base | Dónde | Aspecto |
|---|---|---|---|---|
| `highland_cow` | Vaca de las cumbres | vaca | taiga, colinas ventosas | pelo largo, cuernos anchos |
| `zebu_cow` | Cebú de sabana | vaca | sabanas | joroba y papada |
| `mud_pig` | Cerdo de lodazal | cerdo | pantano | costra de barro y juncos |
| `truffle_pig` | Cerdo trufero | cerdo | bosque oscuro | hocico largo, setas en el lomo |
| `mountain_ram` | Carnero montés | oveja | colinas ventosas, prado | cuernos en espiral |
| `blossom_sheep` | Oveja en flor | oveja | cerezos, bosque de flores | pétalos en la lana |
| `jungle_fowl` | Gallo de selva | gallina | junglas | cola larga de colores |
| `snow_grouse` | Urogallo de nieve | gallina | taiga nevada | plumón blanco, patas con pluma |
| `ice_goat` | Cabra glacial | cabra | picos y laderas nevados | cuernos de hielo |
| `dune_jerboa` | Jerbo de las dunas | conejo | desierto | orejas enormes, cola con borla |
| `meadow_hare` | Liebre de pradera | conejo | prado, bosque de flores | patas largas |
| `glow_mooshroom` | Champivaca luminosa | champivaca | campos de champiñones | sombreros que brillan |
| `iceberg_bear` | Oso de banquisa | oso polar | océanos helados, hielo en púas | placas de hielo en el lomo |
| `reef_turtle` | Tortuga de arrecife | tortuga | playas | corales en el caparazón |
| `ember_frog` | Rana de brasa | rana | manglar | piel roja y negra |
| `geode_bat` | Murciélago de geoda | murciélago | bajo tierra, junto a amatista | alas de cristal |
| `abyssal_squid` | Calamar abisal | calamar | océanos profundos | brazos largos, ojos claros |
| `lantern_squid` | Calamar farol | calamar luminoso | cuevas con agua | farol colgando |
| `reef_dolphin` | Delfín de arrecife | delfín | océanos templados | lomo moteado |
| `terracotta_armadillo` | Armadillo de terracota | armadillo | badlands | placas a capas |
| `ash_fox` | Zorro ceniciento | zorro | arboleda, taiga nevada | pelaje gris, antifaz oscuro |

### Fuera, y por qué

- **Caballos, burros, mulas, camellos, llamas, striders, nautilos:** se montan; el jinete tendría que ir sobre el modelo.
- **Lobos, gatos, loros, ocelotes:** domados se sientan, llevan collar o van al hombro. Cambiar la doma se hará con ellos.
- **Peces, ajolotes, renacuajos:** se cogen con cubo y el cubo no guarda la variante.
- **Abejas, pandas, allays, sniffers:** salen de colmenas, estructuras o huevos, casi nunca solos.

Todos admiten ya variantes por YAML sin modelo.

## Entrega 1.6.0: originales

### Motor

1. **`original: true`** en la variante: no sustituye a nadie; solo sale por `spawn-rules/`. Sus `stats` y `skills` van siempre
   encendidos, porque no cambian nada vanilla. Su `loot-table` sustituye a la de la base.
2. **Sin FMM no aparece.** Un cocodrilo sin modelo sería un ahogado con otro botín.
3. **No se queda.** Se marca como no persistente: se va al descargarse el chunk. Con nombre o correa, se queda.
4. **No es su base.** Los clics de la base (ordeñar, criar, domar) no hacen nada; correa y etiqueta, sí.
5. **`spawn-rules/` gana** `place: SURFACE | CAVE | WATER | AIR` (hoy busca suelo a ±6 bloques y metería ciervos en cuevas),
   `group: [2, 4]` y que se cumplan las `conditions` de la variante (hora, clima).
6. **Rasgo `flee`:** `{distance: 10, sneaking-distance: 4, speed: 1.4}`. Huye del jugador que se acerca de pie. Va en la tarea
   por lotes que ya existe.
7. **Topes `originals:`** aparte: 4 por chunk, 8 por jugador, 40 por especie, 120 por mundo, 6 modelos por jugador.

Las reglas siguen colgadas de las apariciones naturales, sin tarea propia. En un mundo en pacífico saldrán menos.

### Las 20

| id | Nombre | Base | Dónde | Función |
|---|---|---|---|---|
| `deer` | Ciervo | vaca | bosques, taiga | caza; en grupo, huye |
| `boar` | Jabalí | oso polar, a 0,7 | bosques | caza con riesgo: embiste si lo atacan |
| `raccoon` | Mapache | zorro | bosques, de noche | coge lo que hay en el suelo |
| `owl` | Búho | loro | bosque oscuro, taiga, de noche | imita al hostil que tiene cerca: avisa |
| `crow` | Cuervo | loro | llanuras, jardín pálido | ambiente |
| `eagle` | Águila | loro, a 1,4 | montañas, de día | ambiente; suelta plumas |
| `bear` | Oso pardo | oso polar | taiga, bosque | fuerte si lo atacan |
| `puma` | Puma | lobo | sabana, colinas ventosas | caza ovejas y conejos |
| `snake` | Serpiente | lepisma | jungla, pantano, desierto | peligro pequeño: veneno |
| `scorpion` | Escorpión | lepisma | desierto, badlands, de noche | peligro: veneno y lentitud |
| `crocodile` | Cocodrilo | ahogado | pantano, manglar, en el agua | peligro del agua |
| `shark` | Tiburón | delfín | océano profundo | muerde si lo atacan |
| `jellyfish` | Medusa | calamar | océanos templados | pica a quien la golpea |
| `crab` | Cangrejo | tortuga | playas | comida |
| `butterfly` | Mariposa | allay, a 0,5 | prado, flores, cerezos, de día | ambiente |
| `firefly` | Luciérnagas | murciélago | pantano, manglar, de noche | ambiente; luz |
| `beetle` | Escarabajo | cerdo, a 0,4 | bosques, jungla | ingrediente |
| `moss_stag` | Ciervo de musgo | vaca | cuevas frondosas | fantástica; huye, rara |
| `ember_lizard` | Lagarto de ascuas | strider | deltas de basalto | fantástica; anda por la lava |
| `void_moth` | Polilla del vacío | allay | islas del End | fantástica; deja polvo del End |

Las lepismas no se meten en la piedra (`forbid`). Los materiales nuevos usan `fallback` vanilla hasta la fase 8, igual que
los creepers.

## Pruebas

- **Unitarias:** sorteo por manada (misma zona, mismo resultado; proporción correcta en 10 000 zonas), herencia, marca de
  Ranching, topes separados, interruptores apagados, lectura de `place`, `group` y `flee`, y que los YAML del jar validen.
- **Banco 26.1.2 y 26.3:** cada clic con modelo y sin él; criar, crecer y heredar; un animal de Ranching al lado de uno con
  variante; terreno nuevo con manadas; reinicio y descarga de chunk; una granja de 30 vacas; que las originales se vayan; y
  que no quiten sitio a los hostiles.
- **Cliente 26.3:** las 41, adulto y cría donde toque, y la oveja esquilada.

## Por comprobar en el banco antes de dar por bueno el diseño

1. Que el clic de FMM llegue también con la mano vacía y en una cría.
2. Que el modelo de la cría siga al animal cuando crece, sin volver a ponerlo a mano.
3. Que cada especie salga sola en los biomas de la tabla; el bioma que no valga se cambia.
4. Que el delfín y el ahogado sirvan de base para tiburón y cocodrilo.

## Decisiones para Sack

1. Dos entregas (1.5.0 fauna, 1.6.0 originales) en vez de una.
2. Las originales, por la capa de variantes y no por `mobs/`.
3. Monturas, mascotas y peces quedan fuera de esta fase.
4. En main, el terreno ya generado conserva sus animales de siempre; la fauna nueva sale con las apariciones naturales y en
   terreno por explorar. No se convierte a los que ya hay, para no tocar granjas.
