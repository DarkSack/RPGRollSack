# RPGRoll-Seasons — Historial de cambios

Una sección por versión publicada, desde la 1.1.10. Cada una dice qué cambia para quien ya tiene contenido montado.

## 1.1.10 (2026-12-23)

Menús dibujados y arreglos del editor. **Necesita RPGRoll-Lib 1.1.16 o posterior**: actualízala antes; con una más vieja
Seasons se desactiva y la consola lo dice.

- Los 12 menús del Season Studio (`/seasonsadmin browser`) llevan fondo y botones propios si usas SackResourcePack. Tras
  reiniciar, ejecuta `/srp publish`: hasta entonces, y a quien rechace el paquete, se le ven los de cofre.
  `menus.pack: ""` en `config.yml` los deja siempre de cofre, y `/seasonsadmin reload` aplica el cambio.
- Guardar desde el editor borraba el bloque `translations` del archivo. Si perdiste traducciones, recupéralas de una copia
  de tu YAML.
- Guardar un contenido cuyo archivo no se llamaba como su id creaba otro archivo. Ahora escribe sobre el original. Si ya
  tienes dos con el mismo id, borra el que sobre.
- El menú se cierra para que escribas en el chat y vuelve solo, también al cancelar.
- «Volver» lleva al menú anterior. En subestaciones, mobs de temporada y componentes no hacía nada, y en las cuatro listas
  cerraba el Season Studio.
- Un valor mal escrito avisa y no cambia nada. Antes se ignoraba sin decirlo, o borraba lo que había: `taiga -5`, sin «=»,
  vaciaba los modificadores de bioma. También se comprueban el icono, el color, las claves del clima y los ids de eventos.
- El clic derecho vacía la descripción, los tags, los biomas, la vegetación, los eventos, el jefe exclusivo y la estación o el
  calendario fijos de una región. Con el idioma en inglés o portugués, responder «none» o «nenhum» guardaba esa palabra.
- Los parámetros de un componente admiten comas (`MESSAGE text=Cuidado, viene la nieve`) y el nombre de una subestación,
  espacios.
- Los ids nuevos no admiten barras, puntos ni «_» al principio: ese archivo no se cargaba.
