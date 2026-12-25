# Utilities · Fusión de los archivos instalados — diseño

Aprobado por Sack el 2026-12-25.

## Qué y por qué

Al actualizar, un servidor ya instalado solo recibe los archivos nuevos de `blocks/`. `materials.yml`, `recipes.yml`, `fluids.yml` y
`energy.yml` se copian si faltan y no se vuelven a tocar, y un `blocks/<id>.yml` instalado manda sobre el del jar. Así, una máquina nueva
puede llegar sin sus materiales, y un arreglo de equilibrio no llega nunca. Hay que resolverlo antes de la primera venta.

**Meta:** el dueño actualiza el jar, reinicia y tiene todo lo nuevo, con sus cambios intactos.

**No es meta:** un editor de archivos, preguntar entrada por entrada, un comando, ni llevarlo a otros módulos.

**Sería un fracaso:** perder un cambio o un comentario del dueño, dejar un archivo que no se lee, o una receta mitad suya y mitad nuestra.

## Formas de hacerlo

1. **Comparar tres versiones, entrada por entrada (elegida).** El plugin guarda lo que entregó, y así distingue lo que cambió el dueño de lo
   que cambió la versión.
2. **Leer del jar lo que falte, como los idiomas.** Más simple, pero lo borrado volvería siempre y el dueño no vería lo nuevo.
3. **Renovar solo los archivos sin tocar.** Quien cambió una receta se quedaría sin todas las novedades.

Sack decidió que las entradas que el dueño no tocó también reciban los valores nuevos.

## Cómo funciona

`.stock/` en la carpeta de cada plugin guarda la última copia de serie entregada de cada archivo, con la misma ruta. Al arrancar, antes de
leer nada, si el archivo del jar es distinto de esa copia se comparan los tres:

| Entrada en el servidor | De serie: igual que antes | De serie: ha cambiado | De serie: ya no está |
|---|---|---|---|
| Igual que la copia | nada | se actualiza | se quita |
| Cambiada por el dueño | se queda | se queda, y el log lo dice | se queda |
| Borrada por el dueño | sigue borrada | sigue borrada | nada |

Una entrada de serie que no estaba en la copia se añade, salvo que el dueño ya tenga una con ese nombre: entonces se queda la suya y el log
lo dice. Las del dueño que nunca fueron de serie no se tocan.

**Entrada:** una clave de primer nivel. En `materials`, `compression`, `recipes`, `fluids`, `energy`, `tiers`, `network` y `name`, si son
un mapa por líneas, cada hija es una entrada. Todo lo de dentro va junto: una receta es entera del dueño o entera de serie.

**Archivos:** `materials.yml`, `recipes.yml`, `fluids.yml` y `energy.yml` de la base, el archivo de recetas de cada expansión y los de
`blocks/` de todas. Fuera: `config.yml`, `storage.yml`, `performance.yml`, `security.yml`, `command-words.yml` y `lang/`; a los cinco
primeros les vale el valor por defecto del código, y los idiomas ya toman del jar lo que falta.

**El texto se conserva:** se cambian solo las líneas de cada entrada. Los comentarios, el orden y el sangrado del dueño siguen. Si el
archivo es idéntico a la copia, se pone el nuevo entero, con sus comentarios.

**Lo que puede salir mal:**

- Antes de escribir, copia en `backups/archivos-<fecha>/`. Se escribe en un temporal y se cambia de una vez; la copia de serie se renueva
  después. Un corte entre las dos cosas no cambia el resultado: la siguiente vez ya coincide.
- El resultado se vuelve a leer y tiene que dar justo las entradas esperadas. Si no, no se toca nada y se avisa.
- Un archivo del dueño que no se lee, o con una clave repetida, no se toca ni se da por entregado: se reintenta al arrancar.
- Un bloque borrado sigue borrado (`blocks/.copied`, como hoy). Uno movido a una subcarpeta se fusiona donde esté.
- Una expansión de terceros que use `registerRecipes` o `registerBlocks` lo tiene sin hacer nada. La API no cambia.

**Servidor sin `.stock/`:** hoy solo los bancos. La primera vez se añade lo que falte y no se cambia ni quita nada. Puede volver algo que
el dueño borró.

**Log:** una línea por archivo cambiado con cuántas entradas nuevas, actualizadas y quitadas, y dónde está la copia. Una más por cada
entrada que se queda la del dueño cuando la de serie ha cambiado, con el texto de la nueva.

## Límites conocidos

- Un comentario nuevo de una entrada que ya existía solo llega si el archivo estaba sin tocar.
- Un cambio dentro de una lista (`recycle.items`) la hace entera del dueño: ya no recibe lo nuevo de esa lista, pero el log lo enseña.
- Quien reponga a mano archivos de una copia vieja los verá tratados como cambios suyos.

## Mis decisiones

1. Solo al arrancar, no en `/rpgu reload`: los materiales y los bloques ya piden reiniciar.
2. Sin opción para apagarlo: hay copia de cada archivo cambiado.
3. Vive en Utilities. Si otro módulo lo necesita, se pasa a la Lib.
