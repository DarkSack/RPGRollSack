# Catálogo de criaturas y variantes de RPGRoll-Mobs

Estado del Vanilla Overhaul (spec `docs/superpowers/specs/2026-12-13-mobs-vanilla-overhaul-design.md`, §6).
Estados: `diseño`, `código`, `banco OK`, `cliente OK`, `modelo`, `publicado`. En el servidor, `/mobadmin variants`
lista lo que hay cargado. Para añadir otras, `crear-criaturas.md`.

| id | familia | capa | fase | estado | notas |
|---|---|---|---|---|---|
| `arcane_creeper` | creeper | variante | 3 | cliente OK, modelo | 2 %; rasgo —; habilidad creeper_arcane_shield, creeper_arcane_burst, creeper_arcane_levitation, creeper_arcane_weakness |
| `bamboo_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo `leap_obstacle`; habilidad creeper_bamboo_spikes |
| `cave_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo `silent_fuse`; habilidad creeper_cave_in |
| `corrupted_creeper` | creeper | variante | 3 | cliente OK, modelo | 25 %; rasgo `regen_in_tag`; habilidad creeper_corruption |
| `crystal_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo `projectile_reflect`; habilidad creeper_shards |
| `desert_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo `burrow`; habilidad creeper_sand_cloud |
| `end_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo `arrow_blink`; habilidad creeper_warp |
| `ice_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo `freeze_immune`; habilidad creeper_frost |
| `jungle_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo `leap_obstacle`; habilidad creeper_vines |
| `lava_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo `fire_immune`; habilidad creeper_magma |
| `mushroom_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo `spore_trail`; habilidad creeper_spores |
| `ocean_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo `water_breathing`; habilidad creeper_tide_burst |
| `snow_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo `freeze_immune`; habilidad creeper_snow_blanket |
| `soul_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo —; habilidad creeper_soul_flames |
| `swamp_creeper` | creeper | variante | 3 | cliente OK, modelo | 15 %; rasgo —; habilidad poison_cloud |
| `moss_zombie` | zombie | variante | camuflaje | código, modelo | 15 %; cuevas frondosas; roca con musgo; al salir, lentitud de 2 s |
| `birch_skeleton` | skeleton | variante | camuflaje | código, modelo | 15 %; bosques de abedul; tronco de abedul; al salir, lluvia de hojas |
| `rock_spider` | spider | variante | camuflaje | código, modelo | 15 %; picos de piedra y colinas ventosas; roca con grava; al salir, empujón |

Las de camuflaje (spec `docs/superpowers/specs/2026-12-16-mobs-camuflaje-design.md`) llevan el rasgo `ambush`: se quedan
quietas haciéndose pasar por un bloque y atacan a quien se acerca, las golpea o las toca.

Reglas extra (`spawn-rules/`): `nether_basalt_creeper` (ígneo en deltas de basalto), `soul_valley_creeper` (almas en el
valle de arena de almas), `end_islands_creeper` (errante en las islas exteriores) y `mushroom_fields_creeper`
(esporas en campos de champiñones, **apagada**).
