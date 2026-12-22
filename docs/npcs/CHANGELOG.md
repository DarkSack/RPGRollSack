# RPGRoll-NPCs — Historial de cambios

Una sección por versión publicada, desde la 1.1.11. Cada una dice qué cambia para quien ya tiene NPCs montados.

## 1.1.11 (2026-12-21)

Menús dibujados y arreglos del editor. **Necesita RPGRoll-Lib 1.1.16**: actualízala antes; con una más vieja NPCs se
desactiva y la consola lo dice.

- Los 5 menús de `/npc create`, `/npc edit` y `/npc menus` llevan fondo y botones propios si usas SackResourcePack. Tras
  reiniciar, ejecuta `/srp publish`: hasta entonces, y a quien rechace el paquete, se le ven los de cofre.
  `menus.pack: ""` en `config.yml` los deja siempre de cofre. No cambian los menús que abren tus NPCs.
- Guardar un menú desde `/npc menus` borraba su `background`, su `filler`, el `permission` y el `model` de cada ítem y el
  bloque `translations`. Guardar un NPC borraba su `translations`. Si perdiste algo, recupéralo de una copia de tu YAML.
- Guardar un NPC o un menú cuyo archivo no se llamaba como su id creaba otro archivo con ese id. Ahora escribe sobre el
  original. Si ya tienes dos con el mismo id, borra el que sobre.
- `/npc delete` borra el archivo del que se cargó el NPC, nunca un ejemplo que empiece por «_».
- `/npc menus` se cierra para que escribas en el chat, y los cinco menús vuelven solos, también al cancelar.
- En el editor de un menú con 32 ítems o más, los ítems tapaban «Agregar» y «Volver». Ahora tiene una fila más.
