# Mobs, fase 4: las familias que faltaban

Parte de `2026-12-13-mobs-vanilla-overhaul-design.md` (§4.5). Versión 1.4.0.

## Qué entra

22 variantes con modelo propio. Todas son YAML (`variants/`, `loot-tables/`, nombres en `lang/`): se cambian, se apagan
(`replacement_chance: 0`) o se copian sin tocar código.

| id | Nombre | Tipo | Aparece | En el juego |
|---|---|---|---|---|
| `soul_blaze` | Blaze de almas | `BLAZE` | NATURAL, 25 % | En las fortalezas del valle de almas; sus bolas de fuego marchitan. |
| `basalt_blaze` | Blaze de basalto | `BLAZE` | NATURAL, 15 % | Su coraza de basalto te empuja si te acercas a golpearlo. |
| `soul_ghast` | Ghast de almas | `GHAST` | NATURAL, 20 % | Flota sobre el valle de almas; su fuego te deja a oscuras. |
| `magma_ghast` | Ghast ígneo | `GHAST` | NATURAL, 25 % | En los deltas de basalto; cuando acierta, ardes más rato. |
| `toxic_slime` | Slime tóxico | `SLIME` | NATURAL, 20 % | En los pantanos; al reventar a veces deja un charco de veneno. |
| `moss_slime` | Slime musgoso | `SLIME` | NATURAL, 30 % | En las cuevas frondosas; si lo dejas a medias, se cura. |
| `basalt_magma_cube` | Cubo de basalto | `MAGMA_CUBE` | NATURAL, 25 % | En los deltas de basalto; pega como una roca y te lanza. |
| `storm_phantom` | Phantom de tormenta | `PHANTOM` | NATURAL, 50 % | Solo con tormenta eléctrica; su picado aturde. |
| `frost_phantom` | Phantom de escarcha | `PHANTOM` | NATURAL, 40 % | En noches largas sobre la nieve; su picado te entumece. |
| `abyssal_guardian` | Guardián abisal | `GUARDIAN` | NATURAL, 15 % | En los monumentos oceánicos; su rayo apaga la luz. |
| `chorus_shulker` | Shulker de coro | `SHULKER` | CHUNK_GEN, 20 % | En las ciudades del End; sus balas tiran de ti hacia él. |
| `resonant_warden` | Warden resonante | `WARDEN` | NATURAL, 20 % | A veces lo que responde al chillido suena a cristal. |
| `headsman_vindicator` | Vindicador verdugo | `VINDICATOR` | CHUNK_GEN, 25 % | En las mansiones del bosque; lleva la cara tapada. |
| `storm_evoker` | Invocador de tormentas | `EVOKER` | CHUNK_GEN, 35 % | En las mansiones del bosque; cada hechizo lo escuda. |
| `hunter_pillager` | Saqueador cazador | `PILLAGER` | NATURAL, PATROL, 15 % | En puestos y patrullas; a veces dispara tres virotes. |
| `gilded_piglin` | Piglin dorado | `PIGLIN` | NATURAL, CHUNK_GEN, 12 % | Cubierto de oro; sigue comerciando si tú también llevas. |
| `molten_brute` | Bruto fundido | `PIGLIN_BRUTE` | CHUNK_GEN, 30 % | En los bastiones; su hacha sale de la fragua. |
| `fungal_hoglin` | Hoglin fúngico | `HOGLIN` | NATURAL, 20 % | En el bosque carmesí; su embestida suelta esporas que marean. |
| `jungle_spider` | Araña de la selva | `SPIDER` | NATURAL, 15 % | En la jungla; salta de rama en rama y muerde con veneno. |
| `frozen_drowned` | Ahogado congelado | `DROWNED` | NATURAL, 25 % | Bajo el hielo de los océanos helados; su tridente entumece. |
| `swamp_witch` | Bruja del pantano | `WITCH` | NATURAL, 25 % | En los pantanos; sus pociones dejan un charco a tus pies. |
| `soul_enderman` | Enderman de almas | `ENDERMAN` | NATURAL, 20 % | En el valle de almas; no mires sus ojos azules. |

## Lo que hacía falta en el motor

- `SHOOT` salta también con lo que no sale de un arco, y `CAST` con los hechizos. El golpe de los colmillos es del invocador.
- `POTION` y `EFFECT_CLOUD` con `at: target`, para quien ataca de lejos.
- Las criaturas que nacen con una estructura reciben variante (`CHUNK_GEN`): Paper no lanza `CreatureSpawnEvent` con ellas.
- El modelo de un slime sigue a su tamaño.
- Las criaturas propias (`mobs/`) no se convierten en otras al ahogarse, salvo `custom-data: {can-transform: true}`.

## Lo que queda fuera

- Las incursiones (`RAID`) y los generadores (`SPAWNER`): se activan añadiendo el motivo a `reasons`.
- El warden ya está limitado por el propio chillador; no lleva un tope aparte.
- Guardián anciano, devastador, vex, zoglin, brisa, lepisma y endermite: siguen vanilla.

## Por comprobar en el banco y con cliente

Que los ojos del phantom y las capas luminosas del warden no asomen bajo el modelo; el shulker en pared y techo; el slime
al dividirse; el warden al salir del suelo, que el modelo no imita; y una ciudad del End, una mansión y un bastión nuevos.
