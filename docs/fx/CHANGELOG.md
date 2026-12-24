# RPGRoll-FX — Historial de cambios

Una sección por versión publicada, desde la 1.1.10. Cada una dice qué cambia para quien ya tiene contenido montado.

## 1.1.10 (2026-12-23)

Menús dibujados y arreglos del editor. **Necesita RPGRoll-Lib 1.1.16 o posterior**: actualízala antes; con una más vieja
FX se desactiva y la consola lo dice.

- Los 2 menús de `/rpgfx browser` (la lista de efectos y el editor) llevan fondo y botones propios si usas SackResourcePack.
  Tras reiniciar, ejecuta `/srp publish`: hasta entonces, y a quien rechace el paquete, se le ven los de cofre.
  `menus.pack: ""` en `config.yml` los deja siempre de cofre, y `/rpgfx reload` aplica el cambio.
- Guardar un efecto desde el editor borraba el bloque `translations` del archivo. Si perdiste traducciones, recupéralas de
  una copia de tu YAML.
- Guardar un efecto cuyo archivo no se llamaba como su id creaba otro archivo. Ahora escribe sobre el original. Si ya tienes
  dos con el mismo id, borra el que sobre.
- Al añadir un paso, un valor puede llevar comas: `color=#FFD27A,#FF5A1F` o `title=Corre, que viene`. Antes se guardaba solo
  lo que iba delante de la coma.
- Una partícula, un sonido o una poción que no existen avisan y no añaden el paso; antes se guardaban y no sonaba ni se veía
  nada. También se admite el nombre del juego (`sound=entity.villager.yes`). Un retraso negativo avisa; antes pasaba a 0.
- El menú se cierra para que escribas en el chat y vuelve solo, también al cancelar o si lo escrito no vale.
- La lista de efectos y los pasos de un efecto tienen páginas. Antes solo salían los 36 primeros efectos y los 18 primeros
  pasos.
- El clic derecho sobre la descripción la vacía.
- El id de un efecto nuevo no puede llevar barras ni puntos ni empezar por `_`.
