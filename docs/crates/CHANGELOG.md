# RPGRoll-Crates — Historial de cambios

Una sección por versión publicada, desde la 1.1.14. Cada una dice qué cambia para quien ya tiene contenido montado.

## 1.1.14 (2026-12-23)

Menús dibujados y arreglos de los tesoros, la ruleta y el editor. **Necesita RPGRoll-Lib 1.1.16 o posterior**: actualízala
antes; con una más vieja Crates se desactiva y la consola lo dice.

- La ruleta, los cofres de tesoro (de 1 a 6 filas) y los 2 menús de `/crate browser` llevan fondo y botones propios si usas
  SackResourcePack. **Al actualizar**: en `config.yml` pon `menus.pack: auto` (el archivo que ya tienes dice `""`, que los
  apaga), reinicia y ejecuta `/srp publish`. Hasta entonces, y a quien rechace el paquete, se le ven los de cofre.
- Si `menus.pack` apunta a un paquete tuyo, ese paquete tiene que traer también los fondos `crates`, `crate` y `tesoro_1` a
  `tesoro_6`, además de `cofre_premio`. Si no los tiene, usa `auto`.
- Apagar o reiniciar el servidor con un cofre de tesoro abierto borraba lo que quedaba dentro, y el cofre se podía volver a
  abrir con botín nuevo. Ahora lo que queda cae al suelo y el cofre desaparece, como al cerrarlo.
- Un premio con un icono que no es un ítem (`WATER`) rompía la ruleta después de gastar la llave. Ahora sale como papel, y
  una llave de un material así sale como gancho de cuerda.
- `GIVE_ITEM` entrega cantidades grandes de pila en pila.
- La lista de cajas y los premios de una caja tienen páginas; antes solo salían los 36 primeros. Con 36 premios, el botón de
  añadir tampoco funcionaba.
- Los hologramas ya puestos cambian al editar la caja, sin `/crate reload`. El clic derecho sobre el holograma lo vacía, y
  una caja sin líneas se queda sin él.
- El menú se cierra para que escribas en el chat y vuelve solo, también al cancelar o si lo escrito no vale.
- Un id, un material, un peso o un premio no válidos avisan y no cambian nada.
- Guardar una caja desde el editor borraba el bloque `translations` y, si su archivo no se llamaba como su id, creaba otro.
  Si ya tienes dos con el mismo id, borra el que sobre.
- La caja de ejemplo y los premios que se añaden desde el editor ya no traen un mensaje fijo en español: lo dice la ruleta, en
  el idioma del servidor. Las cajas que ya tenías no cambian.
