# RPGRoll-Chat — Historial de cambios

Una sección por versión publicada, desde la 1.1.12. Cada una dice qué cambia para quien ya tiene contenido montado.

## 1.1.12 (2026-12-23)

Menús dibujados y arreglos del editor. **Necesita RPGRoll-Lib 1.1.16 o posterior**: actualízala antes; con una más vieja
Chat se desactiva y la consola lo dice.

- Los 8 menús de `/chatadmin browser` (canales, roles, emotes e idiomas, con sus editores) llevan fondo y botones propios si
  usas SackResourcePack. Tras reiniciar, ejecuta `/srp publish`: hasta entonces, y a quien rechace el paquete, se le ven los
  de cofre. `menus.pack: ""` en `config.yml` los deja siempre de cofre, y `/chatadmin reload` aplica el cambio.
- Guardar un canal, un rol o un emote desde el editor borraba el bloque `translations` del archivo. Si perdiste traducciones,
  recupéralas de una copia de tu YAML.
- Guardar un contenido cuyo archivo no se llamaba como su id creaba otro archivo. Ahora escribe sobre el original. Si ya
  tienes dos con el mismo id, borra el que sobre.
- El menú se cierra para que escribas en el chat y vuelve solo, también al cancelar.
- Un color, un icono o un sonido que no existen avisan y no cambian nada; antes se guardaban. El formato de un canal tiene que
  llevar `{message}`.
- El clic derecho vacía los permisos, el sonido, el prefijo, el sufijo, las razas de un idioma y el mensaje con objetivo de
  un emote. Antes no se podía desde el menú.
- Las listas de roles, emotes e idiomas tienen páginas. Antes solo salían los 36 primeros.
- «Volver» funciona al entrar con `/chatadmin editor <canal>`: lleva a la lista de canales.
- Los canales con color `#RRGGBB` se ven de su color en la lista; antes salían en blanco.
- Los comandos de jugador tienen nombre en español y portugués: `/canal unirse|salir|cambiar`, `/ignorar`, `/idioma
  aprender|hablar`. Los nombres en inglés siguen funcionando.
