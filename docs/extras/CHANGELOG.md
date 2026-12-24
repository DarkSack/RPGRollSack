# RPGRoll-Extras — Historial de cambios

Una sección por versión publicada, desde la 1.1.14. Cada una dice qué cambia para quien ya tiene contenido montado.

## 1.1.14 (2026-12-24)

Menús dibujados y arreglos de los warps y del panel de necesidades. **Necesita RPGRoll-Lib 1.1.16 o posterior**, como la
1.1.13.

- El menú del servidor, los warps, las cerraduras, las mochilas (de 2 a 6 filas) y las seis vistas de `/extrasadmin menu`
  llevan fondo y botones propios si usas SackResourcePack. **Al actualizar**: en `config.yml` pon `menus.pack: auto` (el
  archivo que ya tienes dice `""`, que los apaga), reinicia y ejecuta `/srp publish`. Hasta entonces, y a quien rechace el
  paquete, se le ven los de cofre.
- Si `menus.pack` apunta a un paquete tuyo, ese paquete tiene que traer todos los fondos y modelos de
  `resourcepack/assets/rpgroll_extras`. Si no los tiene, usa `auto`.
- Cada menú de `menus/` puede elegir su fondo con `background:`: `auto` (o sin ponerlo) usa el de su número de filas, con
  hueco en todas las casillas; `none`, un cofre normal; un nombre suelto, uno del módulo (`servidor`, `destinos`); y
  `namespace:ruta`, el de otro paquete, como hasta ahora. En una instalación nueva, `servidor` y `destinos` traen el suyo.
- En las mochilas, los cristales de `backpacks.yml` (relleno, pestañas y espacio bloqueado) se cambian por el dibujo. Si
  pusiste otro material, se ve el tuyo.
- El teclado de las cerraduras enseña cuántas cifras llevas; antes había que pasar el ratón por el cartel. Al abrir una
  ajena no se ve cuáles son.
- `/warps` tiene páginas; antes solo salían los 45 primeros. «Crear un warp aquí» encuentra un nombre libre: con
  `max-per-player` mayor que 2, el tercero fallaba por nombre repetido.
- En el panel, un error de escritura en un YAML hacía que el siguiente clic guardara el archivo sin nada más. Ahora avisa y
  no lo toca.
- Las listas de mundos y de jugadores del panel tienen páginas, y si alguien entra o sale con la lista abierta el clic sigue
  siendo del que se ve.
