# RPGRoll YAML

Editor de contenido para RPGRoll y todos sus módulos: ítems, mobs, hechizos, misiones, muebles, mazmorras…
Entiende cada archivo por la carpeta en la que está, tanto en el servidor (`plugins/RPGRoll-Items/packs/…`)
como en el repositorio (`items/src/main/resources/packs/…`).

## Qué hace

- **Autocompletado**: las claves que lee cada archivo, sus valores, ids de otros contenidos, materiales, sonidos,
  modelos, colores (`&`) y placeholders (`%`). Los materiales también se encuentran por su nombre en español.
- **Selector visual** (`Ctrl+Alt+I`, o la paleta de arriba a la derecha): con el cursor en un material, un modelo o
  un ítem, abre una cuadrícula con dibujos y el modelo elegido en 3D. Se arrastra para girarlo, la rueda acerca,
  `Enter` o doble clic lo escribe en el archivo.
- **Vista previa**: un dibujo pequeño delante de cada material y modelo, y uno grande al pasar el ratón.
- **Colores**: cada cosa con el suyo (clave, id, referencia, número, opción…) y los textos con `&`, MiniMessage y
  degradados como se ven en el juego.
- **Avisos** mientras escribes: claves mal escritas, valores que no existen, referencias a contenido que no está, ids
  repetidos y modelos que faltan, con el arreglo a un clic (`Ctrl+.`).
- **Formulario para todos los módulos** (icono de arriba a la derecha, o en el panel): los campos a la derecha del YAML, tanto
  del contenido como de los ajustes (`config.yml` y compañía, en «Ajustes» de cada plugin). Cada cambio toca solo su línea:
  los comentarios, el orden y las comillas se quedan como estaban, y se deshace con `Ctrl+Z`. Si el archivo lleva varias
  fichas, como los muebles, se abre la del cursor. Los ítems enseñan su tooltip, los mobs su nombre flotante y lo demás sus
  textos, dibujados con la letra del juego. Las armas y armaduras llevan además en el juego los datos de su material, que
  aquí solo se avisan. En los idiomas (`lang/`) enseña debajo el
  mismo texto en español y lo que falta por traducir. Los datos guardados también se abren, pero el servidor los reescribe
  mientras está encendido.
- **Servidor**: compara tu contenido con el del servidor, súbelo con copia previa, recarga los plugins y deshaz. Ver abajo.
- **Mazmorras sin colocar**: en un servidor, avisa si una mazmorra sigue con las coordenadas de ejemplo o si ocupa el
  mismo sitio que otra.
- **Cambiar un id** (`F2`, o clic derecho en el panel): lo cambia en su archivo, en el nombre del archivo y en todo lo que lo
  usa. Lo que solo lo nombra dentro de un texto, como un comando, no lo toca: te dice dónde está.
- **Contenido que nada usa** (menú `…` del panel): ítems que nada da, criaturas que no aparecen, botines, comportamientos y
  tratos sueltos. Abre la carpeta `plugins` entera para que cuente todos los módulos.
- **Formato** (`Shift+Alt+F`): sangría y espacios. No cambia nunca los datos ni los comentarios; si el archivo tiene
  un error de YAML no lo toca y avisa.
- **Contenido nuevo** (`+` en el panel de RPGRoll): eliges qué, el nombre y la carpeta, y parte de una plantilla que ya
  funciona o de una copia de algo que ya tienes.
- **Ejemplo completo** de cada tipo de archivo, con todas sus opciones comentadas.
- **Revisar todo**: pasa los avisos por todas las carpetas abiertas a la vez.
- Ir a la definición (`F12`) y ver dónde se usa algo (`Shift+F12`).

## Los dibujos

Los de RPGRoll salen de los modelos de las carpetas abiertas (`assets/<nombre>/items`, `.bbmodel`). Los de Minecraft y
los nombres en español se leen del Minecraft que tengas instalado (1.21.4 o posterior); no van dentro de la extensión porque son de
Mojang. Si no lo encuentra, pon la ruta del `.jar` en `rpgroll.minecraftJar`.

Las cabezas (`skull-texture`) se bajan de `textures.minecraft.net`. Se desactiva con `rpgroll.downloadHeads`.

## Conectar con el servidor

En el panel de RPGRoll, «Servidor» › *Conectar con el servidor*. Son tres pasos: la dirección, la carpeta `plugins` (la busca
sola) y la orden que manda comandos a la consola de Minecraft (`rcon-cli {command}`, por ejemplo). Entra con el `ssh` de tu
equipo y tu clave: la extensión no pide ni guarda contraseñas. El servidor tiene que ser Linux.

- **Comparar** dice qué has cambiado tú, qué ha cambiado en el servidor y qué ha cambiado en los dos sitios. Al pulsar un archivo se
  ven las diferencias. Los datos guardados de los jugadores no entran nunca.
- **Subir** pide confirmación, con la lista de archivos. No sube YAML con errores ni pisa lo que alguien haya cambiado desde que
  comparaste. Si algo falla antes de colocar los archivos, el servidor se queda como estaba. Antes guarda una copia en
  `rpgroll-copias` (se cambia en `rpgroll.server.backups`).
- **Recargar** usa el comando de cada plugin y enseña lo que sale en la consola.
- **Deshacer la última subida** devuelve lo que había, si nadie lo ha tocado después.
- **Descargar todo el contenido** crea una copia de trabajo en una carpeta nueva. Los archivos con contraseñas se quedan en el
  servidor.
- No borra archivos del servidor: si quitas uno aquí, allí sigue.

## Ajustes

| Ajuste | Qué hace |
| --- | --- |
| `rpgroll.validate` | Avisos |
| `rpgroll.gameColors` | Textos con el color del juego |
| `rpgroll.inlineIcons` | Dibujo delante de cada material o modelo |
| `rpgroll.minecraftJar` | `.jar` del cliente de Minecraft |
| `rpgroll.downloadHeads` | Bajar la textura de las cabezas |

Si un archivo está fuera de su carpeta, pon en la primera línea qué es: `# rpgroll: items/packs`.

## Otros editores

El servidor es LSP normal y funciona en cualquier editor que lo admita. Tiene todo menos el selector y el panel.

```
node dist/server.cjs --stdio
```

- **JetBrains** (con el plugin LSP4IJ): *Settings › Languages & Frameworks › Language Servers › +*, ese comando y
  el patrón `*.yml`.
- **Neovim** (0.11 o posterior):
  ```lua
  vim.lsp.config("rpgroll", { cmd = { "node", "/ruta/dist/server.cjs", "--stdio" }, filetypes = { "yaml" }, root_markers = { "plugins", ".git" } })
  vim.lsp.enable("rpgroll")
  ```

## Desarrollo

```
npm install
npm run schema   # vuelve a sacar claves y valores del código Java y del contenido (necesita JDK 25)
npm test
npm run package  # crea el .vsix
```

`data/schema.json` se genera: no se edita a mano. Hay que repetir `npm run schema` cuando un módulo cambia lo que lee
de sus YAML. Lo que el código no dice se corrige en `schema/overrides.json`.
