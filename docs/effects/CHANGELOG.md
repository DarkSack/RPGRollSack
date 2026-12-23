# RPGRoll-Effects — Historial de cambios

Una sección por versión publicada, desde la 1.1.10. Cada una dice qué cambia para quien ya tiene efectos montados.

## 1.1.10 (2026-12-22)

Menús dibujados y arreglos del editor. **Necesita RPGRoll-Lib 1.1.16 o posterior**: actualízala antes; con una más vieja
Effects se desactiva y la consola lo dice.

- Los 5 menús de `/rpgeffects browser` llevan fondo y botones propios si usas SackResourcePack. Tras reiniciar, ejecuta
  `/srp publish`: hasta entonces, y a quien rechace el paquete, se le ven los de cofre. `menus.pack: ""` en `config.yml`
  los deja siempre de cofre.
- Guardar un efecto borraba su bloque `translations`. Si perdiste algo, recupéralo de una copia de tu YAML.
- Guardar un efecto cuyo archivo no se llamaba como su id creaba otro archivo con ese id. Ahora escribe sobre el original.
  Si ya tienes dos con el mismo id, borra el que sobre.
- «Volver» en Condiciones, Componentes y Acumulación no regresaba al editor.
- El menú se cierra para que escribas en el chat y vuelve solo, también al cancelar.
- En Acumulación, el clic derecho vacía «Se transforma en», las etiquetas y los conflictos; antes no se podía desde el
  menú.
- Tras cambiar la categoría o limpiar la búsqueda, la lista dejaba de responder a los clics.
- «Visible en HUD» mostraba `&e` delante del nombre.
