# RPGRoll-Quests — Historial de cambios

Una sección por versión publicada, desde la 1.1.13. Cada una dice qué cambia para quien ya tiene misiones montadas.

## 1.1.14 (2026-12-24)

- Sin Vault, la acción `GIVE_MONEY` fallaba y las acciones que iban detrás no se ejecutaban. Ahora no hace nada y sigue.

## 1.1.13 (2026-12-21)

Menús dibujados y arreglos del editor. Mismos requisitos que la 1.1.12: RPGRoll-Lib 1.1.16. Cambia el jar y reinicia.

- Los 4 menús de `/questadmin browser` (misiones, editor de misión, regiones y editor de región) llevan fondo y botones
  propios si usas SackResourcePack. Tras reiniciar, ejecuta `/srp publish`: hasta entonces, y a quien rechace el paquete,
  se le ven los de cofre. `menus.pack: ""` en `config.yml` los deja siempre de cofre.
- El menú se cierra para que escribas en el chat y vuelve solo, también al cancelar. Antes había que cerrarlo a mano, y
  el editor de misión no volvía.
- Guardar desde el editor borraba el bloque `translations` de la misión o la región. Si perdiste alguno, recupéralo de una
  copia de tu YAML.
- Guardar una misión o región cuyo archivo no se llamaba como su id creaba otro archivo con ese id. Ahora escribe sobre el
  original. Si ya tienes dos con el mismo id, borra el que sobre.
