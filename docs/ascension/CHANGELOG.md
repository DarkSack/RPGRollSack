# RPGRoll-Ascension — Historial de cambios

Una sección por versión publicada, desde la 1.1.10. Cada una dice qué cambia para quien ya tiene contenido montado.

## 1.1.10 (2026-12-23)

Menús dibujados y arreglos del editor. **Necesita RPGRoll-Lib 1.1.16 o posterior**: actualízala antes; con una más vieja
Ascension se desactiva y la consola lo dice.

- Los 20 menús de `/ascendadmin browser` (10 listas y 10 editores) llevan fondo y botones propios si usas
  SackResourcePack. Tras reiniciar, ejecuta `/srp publish`: hasta entonces, y a quien rechace el paquete, se le ven los de
  cofre. `menus.pack: ""` en `config.yml` los deja siempre de cofre.
- Guardar un contenido cuyo archivo no se llamaba como su id creaba otro archivo solo con el id y el nombre. Pasaba con
  los de fábrica `factions/reino.yml`, `secrets/dragon_blood.yml` y `secrets/phoenix_rebirth.yml`. Ahora escribe sobre el
  original. Si ya tienes dos con el mismo id (por ejemplo `kingdom.yml` junto a `reino.yml`), borra el que sobre.
- Guardar una evolución, especialización, afinidad o rango de prestigio borraba su bloque `translations`; en los demás
  tipos el nombre nuevo se ignoraba si estaba traducido. Si perdiste traducciones, recupéralas de una copia de tu YAML.
- El menú se cierra para que escribas en el chat y vuelve solo, también al cancelar y cuando hay dos preguntas seguidas.
- El clic derecho vacía las listas, los mapas de valores, la afinidad opuesta y la descripción del logro.
- Escribir un valor sin «=» (`health 4`) borraba todos los del campo; ahora avisa y no cambia nada.
- Las listas ya no guardan los espacios que siguen a las comas.
- Los títulos de los editores muestran el nombre sin sus colores y son más cortos. Si ya tenías la carpeta `lang/`,
  conserva los títulos largos: borra tu archivo de idioma para regenerarlo, si no lo has editado.
