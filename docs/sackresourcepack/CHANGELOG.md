# SackResourcePack — Historial de cambios

Una sección por versión publicada, desde la 1.1.11. Cada una dice qué cambia para quien ya lo tiene montado.

## 1.1.12 (2026-12-23)

- Si sirves `build/resourcepack.zip` con un servidor web aparte (Caddy, nginx…) en Linux, la 1.1.11 dejaba el archivo legible
  solo para el usuario del servidor de Minecraft y la descarga respondía 403. Vuelve a tener los permisos normales. Tras
  actualizar desde la 1.1.11, ejecuta `/srp rebuild` una vez. Con el servidor HTTP del plugin o `remote-upload` no había fallo.

## 1.1.11 (2026-12-23)

Menús dibujados y arreglos del panel. Sigue sin depender de ningún otro plugin.

- Los 2 menús de `/srp gui` (el panel y el explorador de assets) llevan fondo y botones propios. Van en el paquete desde el
  primer arranque; si subes el paquete a otro sitio, ejecuta `/srp publish`. Quien no tenga el paquete ve los de cofre.
  `menus.pack: ""` en `config.yml` los deja siempre de cofre, y `/srp reload` aplica el cambio.
- Tras `/srp rebuild` (o `/srp validate` con cambios), a quien entraba le fallaba la descarga del paquete hasta el siguiente
  `/srp publish`: se servía el archivo nuevo con la huella del anterior. Arreglado, salvo con `remote-upload` activo, donde se
  sigue anunciando el publicado.
- Reconstruir sin cambios da el mismo paquete, con la misma huella: los jugadores no lo vuelven a descargar. Tras actualizar
  se descarga una vez.
- El panel se actualiza solo al terminar de construir. Antes enseñaba el resultado anterior.
- Publicar un paquete con errores avisa en el chat; antes solo salía en la consola.
- El explorador se abre sin parar el servidor. Con 46.000 archivos lo dejaba congelado un momento cada vez.
- Las texturas de `textures/models/` salen como texturas, no como modelos. Hay un filtro para las definiciones de ítem
  (`items/`), que se ven con su propio modelo, y los tipos están traducidos.
- El módulo dueño de cada archivo sale también después de reiniciar; antes ponía «?».
- Se quitan las cabezas de vista previa de las texturas, que nunca se vieron: Minecraft solo admite texturas de cabeza de sus
  propios servidores. Con ellas desaparece la ruta HTTP `/assets/`, que servía archivos sueltos del paquete.
