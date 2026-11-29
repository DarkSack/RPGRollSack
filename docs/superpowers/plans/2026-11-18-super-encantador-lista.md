# Súper encantador con lista — plan

> Ejecución: inline (superpowers:executing-plans), como el plan de los menús Forja.

**Goal:** que el súper encantador muestre todos los encantamientos aplicables (vanilla y del plugin) con barra de niveles, coste total y botón Encantar.
**Architecture:** lógica pura en `EnchantPlan` (niveles destino, conflictos, coste) probada sin servidor; `SuperEnchanter` construye las entradas desde el ítem y aplica el plan; `SuperEnchanterGUI` pinta 6 filas; `menus.py` dibuja el fondo y las casillas.
**Spec:** `docs/superpowers/specs/2026-11-18-super-encantador-lista-design.md`

## Global Constraints
- Ids: vanilla `minecraft:<clave>`, plugin `rpgroll:<id>`.
- Nada se cobra hasta Encantar; se comprueba que el ítem de la mano sigue siendo el mismo.
- Sin libros, sin maldiciones, sin tesoros salvo `treasure: true`.
- Compilar o desplegar: solo con el OK de Sack.

## Review Focus
- Ítem cambiado entre abrir y pagar (otro ítem, mismo tipo con otros encantamientos).
- Encantamiento presente pero no editable (Reparación, maldición) que choca con uno de la lista.
- Tope vanilla por encima de VIII (`caps` > 8).
- Jugador en creativo (no paga).
- Ítem sin ninguna entrada aplicable.

### Task 1: `EnchantPlan` (station/EnchantPlan.java) + `EnchantPlanTest`
- Produces: `EnchantPlan(List<Entry>, Prices)`, `editable()`, `target(id)`, `set(id, level) -> boolean`, `blocked(id)`, `blockers(id)`, `cost() -> Cost(xp, lapis)`, `changes() -> Map<String,Integer>`, `reset()`.
- Tests: tope y 0; coste vanilla bajo/sobre máximo; coste del plugin por rareza; bajar gratis; conflicto bloquea y se libera al quitar; entrada fija bloquea sin listarse; orden; `changes()` solo lo distinto.

### Task 2: `SuperEnchanter`
- Lee `treasure`, `vanilla-levels`, `vanilla-lapis`, `rarity-levels`, `rarity-lapis`; recibe `EnchantmentManager` y `EnchantmentItem`.
- `plan(ItemStack) -> EnchantPlan`, `apply(Player, ItemStack expected, EnchantPlan) -> String` (clave de mensaje).
- `open` abre con cualquier ítem (no libro) que tenga al menos una entrada.

### Task 3: `SuperEnchanterGUI` (54 casillas) + textos es/en/pt_BR.

### Task 4: `menus.py`: fondo `super_encantador` de 6 filas y modelos `enc_*`; ejecutar el script; revisar la hoja.

### Task 5: `./gradlew :enchantments:test` y pedir el OK para compilar.
