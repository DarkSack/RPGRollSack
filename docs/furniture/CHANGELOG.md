# RPGRoll-Furniture — Historial de cambios

Una sección por versión publicada, desde la 1.1.14. Cada una dice qué cambia para quien ya tiene contenido montado.

## 1.1.15 (sin publicar)

- Los muebles que guardan se ofrecen a otros plugins con la interfaz de RPGRoll-Lib 1.1.19: las tuberías y el indexador de RPGRoll-Utilities meten
  y sacan de ellos, también con el mueble abierto. Uno que comparten varios jugadores solo lo usa quien puede recogerlo.
- Sigue valiendo RPGRoll-Lib 1.1.16; con una anterior a la 1.1.19 todo funciona menos esto.
- **Al actualizar** no hay que tocar nada.

## 1.1.14 (2026-12-23)

Menús dibujados y arreglos del catálogo y el carpintero. **Necesita RPGRoll-Lib 1.1.16 o posterior**: actualízala antes; con
una más vieja Furniture se desactiva y la consola lo dice.

- El catálogo, el carpintero, los muebles que guardan y las papeleras (de 1 a 6 filas) llevan fondo y botones propios si usas
  SackResourcePack. **Al actualizar**: en `config.yml` pon `menus.pack: auto`, reinicia y ejecuta `/srp publish`. A quien no
  tenga el paquete se le ven los de cofre, también en un almacén abierto por varios a la vez.
- Sin Vault, el primer mueble con precio rompía el menú.
- El administrador que saca muebles del catálogo con el inventario lleno ya no los pierde: caen al suelo.
- Mayús+clic en el carpintero fabrica los que alcancen y no se queja al acabarse el material.
- Un carpintero propio sin traducir sale con su nombre legible, y una categoría con un icono que no es un ítem, con tablas.
