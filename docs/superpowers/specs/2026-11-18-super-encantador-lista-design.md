# Súper encantador con lista de encantamientos (estilo Enchanting Plus) — diseño

Fecha: 2026-11-18. Módulo: RPGRoll-Enchantments (`station/SuperEnchanter*`) y el dibujo en
`sackito-network/infra/maquinas/menus.py`.

## Para qué

Sack quiere que el súper encantador funcione como el mod Enchanting Plus: el jugador ve **todos** los
encantamientos que admite el ítem, elige cuáles y a qué nivel, ve el coste total y confirma. Pidió
que entren los vanilla **y los del plugin** (los 18 de RPGRoll-Enchantments).

Hoy la estación solo sube por encima del máximo vanilla los encantamientos que el ítem ya tiene. Esa
función queda dentro de la nueva: subir más allá del máximo sigue costando como ahora.

## Objetivos

- Lista paginada de encantamientos aplicables al ítem de la mano: vanilla compatibles y del plugin
  cuya categoría encaja.
- Por fila, una barra de niveles: un clic en una casilla fija el nivel destino. Se puede subir, bajar
  o quitar (nivel 0).
- Coste total visible antes de pagar (niveles de experiencia + lapislázuli); un botón Encantar aplica
  todos los cambios de golpe.
- Conflictos calculados sobre el resultado final: si en el plan quitas Filo, Golpe aplastante deja de
  chocar.

## No objetivos

- Meter el ítem dentro del menú (sigue siendo el de la mano, como ahora: no se puede perder).
- Encantar libros (se podrían fabricar libros sin límite y romper la economía).
- Maldiciones: ni se añaden ni se quitan aquí.
- Devolver experiencia al bajar o quitar un encantamiento.

## Anti-objetivos

- Que salga más barato que la mesa vanilla o los libros del plugin: la estación cuesta una estrella
  del Nether y es lo cómodo, no lo barato.
- Que un clic sin querer cobre: nada se cobra hasta el botón Encantar.

## Diseño de la interfaz (cofre de 6 filas, fondo dibujado en estilo Forja, acento cian)

```
fila 0  [ banner ........ (ítem de la mano en 4) ........ ✕ cerrar en 8 ]
fila 1  [libro] [I][II][III][IV][V][VI][VII][VIII]
fila 2  [libro] [I][II][III] ...
fila 3  [libro] ...
fila 4  [libro] ...
fila 5  [◀ 45] [coste XP 47] [coste lapis 48] [✔ Encantar 49] [↺ Deshacer 51] [▶ 53]
```

- **Libro (columna 0):** nombre con el color de su rareza (vanilla en morado), nivel actual → nivel
  destino, descripción corta, y si choca con algo, con qué.
  Clic izquierdo sube uno, clic derecho baja uno (para los topes por encima de VIII).
- **Casillas de nivel (columnas 1–8):** verde = ya lo tiene; amarillo = se lo vas a poner (entre el
  actual y el destino); rojo tenue = quitarás ese nivel; vacío = disponible; no se pinta = por encima
  del tope. Las filas en conflicto se ven en gris y no dejan subir.
- Orden: primero los que el ítem ya tiene, luego los del plugin por rareza, luego los vanilla por nombre.
- Páginas de 4 encantamientos con ◀ ▶ abajo.

## Reglas

- **Vanilla aplicable:** `Enchantment#canEnchantItem(item)`, sin maldiciones, sin los de
  `excluded`. Los de tesoro (Reparación, Paso helado, Velocidad del alma, Sigilo veloz…) quedan fuera
  por defecto (`treasure: false` en config) para que aldeanos y botín sigan valiendo.
- **Del plugin aplicable:** `EnchantmentItem#isCategoryAllowed(item, ench)`.
- **Tope:** vanilla = el `cap()` de hoy (máximo vanilla + `extra-levels`, `caps`, `hard-cap`).
  Plugin = su `max-level` (no pasan de su máximo).
- **Conflictos:** vanilla con `conflictsWith`; plugin con sus `conflicts`; sobre el estado final.
- **Coste por nivel subido** (se suma cada escalón del actual al destino):
  - vanilla hasta su máximo: `vanilla-levels` × nivel (config, 2 por defecto) y `vanilla-lapis` lapis
    por escalón (config, 3);
  - vanilla por encima del máximo: lo de hoy (`base-levels` + `step-levels`…, `lapis-per-level`);
  - plugin: niveles = `rarity-levels.<RAREZA>` × nivel, lapis = `rarity-lapis.<RAREZA>` (config con
    valores por defecto: COMMON 3/4 … DIVINE 30/48).
  - Bajar o quitar no cuesta nada y no devuelve nada.
- Se cobra al pulsar Encantar si el jugador sigue teniendo el mismo ítem en la mano y puede pagar;
  si no, mensaje y no se toca nada.

## Llamadas mías (corregibles)

- Seis filas para que quepan 4 encantamientos por página más la barra de abajo.
- 8 casillas de nivel: alcanzan para los topes de hoy (el más alto es VIII). Un tope mayor se sube con
  el libro; queda como atajo documentado.
- Tesoros fuera por defecto; los costes de arriba son de partida y se ajustan en config.

## Lo que queda al implementador

- Textos en es/en/pt_BR.
- Iconos de casillas: modelos `sackito:menus/` nuevos (nivel lleno, por poner, por quitar, bloqueado)
  reutilizando los de la cantera donde valgan; sin pack, cristales de colores.
