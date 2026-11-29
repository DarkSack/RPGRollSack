# Menú de admin de necesidades y orden de cofres — diseño

Aprobado por Sack el 2026-11-18. Módulo: RPGRoll-Extras.

## Por qué
Sack quiere controlar sed, fatiga, estrés ("ansiedad"), oxígeno y temperatura sin editar YAML ni
escribir comandos, y que los jugadores puedan acomodar cofres e inventario.

## Approaches
- Menú: (a) menú que escribe los YAML y recarga — elegido, el estado vive donde ya vive; (b) estado
  aparte en un archivo propio — descartado, duplica la fuente de verdad.
- Velocidad: (a) multiplicador global por necesidad en `config.yml` (`needs-speed`) aplicado en el
  mismo punto que los modificadores de raza/clase — elegido; (b) reescribir decay/regeneración de
  cada YAML — descartado, las reglas de regeneración son listas con signos mezclados.
- Orden: (a) gesto (clic central / Shift+clic en casilla vacía) + `/ordenar` — elegido por Sack;
  (b) ítem varita — descartado por Sack.

## Menú de admin (`/extrasadmin menu`, permiso `rpgrollextras.admin.*`)
- Portada: una entrada por necesidad cargada, Temperatura, AFK, Mundos, Jugadores.
- Necesidad: encender/apagar (`enabled` en `stats/<id>.yml`), velocidad ×0.25/0.5/1/1.5/2/3
  (`needs-speed.<id>` en `config.yml`), reiniciar al morir (`reset-on-death`). Máx y ritmo solo info.
- Temperatura: encender/apagar (`enabled` nuevo en `temperature.yml`, por defecto true).
- AFK: `afk.pause-stats` y `afk.idle-seconds` ±60 (mínimo 60).
- Mundos: mundos cargados; clic alterna su presencia en `stats-disabled-worlds`.
- Jugadores: cabezas de conectados → por necesidad −10/+10/llenar/vaciar; condiciones activas
  (clic cura); Curar todo (llena necesidades "que bajan" a su máximo, las que suben —start 0— a 0,
  quita condiciones); Inmune sí/no.
- Inmune: guardado en el PDC del jugador; sin decay, sin regeneración, sin umbrales; al activarlo
  se quitan las condiciones que pusieron sus umbrales.
- Cada cambio de ajuste global se guarda en el YAML con `YamlConfiguration` (Paper conserva
  comentarios) y llama al mismo reload que `/extrasadmin reload`.

## Orden
- Disparadores: clic central o Shift+clic en una casilla VACÍA; `/ordenar` (inventario propio);
  `/ordenar on|off` por jugador (PDC). Permiso `rpgrollextras.sort` (todos).
- Contenedor: solo inventarios de bloque (cofre, cofre doble, barril, shulker, tolva, dispensador,
  soltador) y el cofre de ender. Nunca menús de plugin (holder null) ni mochilas.
- Inventario propio: casillas 9–35. Barra, armadura y mano secundaria intactas.
- Algoritmo: junta montones similares (`isSimilar`) hasta su tamaño máximo; orden por grupo
  (bloques, herramientas, armas y armadura, comida, materiales, resto) y luego por nombre de material.
- `inventory-sort.enabled` en `config.yml` (true).

## Lo que queda al builder
Distribución exacta de casillas del menú, iconos vanilla, textos es/en/pt_BR.
