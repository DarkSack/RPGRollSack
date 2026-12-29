# RPGRoll Cooking 0.5.0, parte B: platos, ahumador y barril

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** los 38 platos y bebidas del catálogo que faltan, con sus preparaciones, en la mano y servidos en 3D, y las dos estaciones que piden.

**Architecture:** todo sale de `tools/cooking/`: `contenido.py` escribe los YAML, `iconos.py` los iconos, `platos.py` los platos en 3D y
`estaciones.py` las estaciones. En Java solo se añaden dos valores a `StationKind`; el ahumador usa el menú y el combustible del horno,
y el barril, el menú de las que van solas.

**Tech Stack:** Java 25, Paper API 26.1.1, JUnit 5, Python con Pillow.

**Spec:** `docs/superpowers/specs/2026-12-21-cooking-design.md` (§4, §6, §7) y `2026-12-21-cooking-catalogo.md`

## Global Constraints

- Las recetas son las de `tools/cooking/catalogo.py`; no se cambian cantidades.
- Como mucho 6 ingredientes por receta. Todo intermedio se usa en algo.
- Ítem material vanilla con `item_model`; iconos de 16 px con contorno, como los de la 0.4.0; un plato servido cabe en 14 × 14 × 9.
- Textos en es, en y pt_BR. Todo menú con fondo dibujado: las dos estaciones reutilizan fondos que ya existen.
- Los ids y dibujos de la 0.4.0 no cambian.

## Decisiones [Claude]

1. **La mesa de banquetes y sus 7 platos pasan a la parte C.** Sin porciones, un banquete sería un plato más. Con ellos se van la
   sidra dorada y la ensalada de la huerta, que solo se usan ahí.
2. **Ahumador:** `Group.OVEN`, gasta combustible como el horno. **Barril:** `Group.TIME`; 10 minutos por tanda.
3. **Efectos:** los platos nuevos usan los ocho que hay y nueve más: `nimble` (asiáticos, ataque más rápido), `awake` (café y tónico),
   `moonlit` (infusión lunar, visión nocturna) y uno por cada alimento RPG de una ración, menos los que comparten: `explorer`, `miner`,
   `warrior`, `revitalized`, `focused`, `enduring` y `arcane`. Ninguno pasa del 12 %.
4. **El alimento arcano da suerte**, no maná: el maná pide un gancho de Magic que no existe.

## Review Focus

1. **Un servidor con la 0.4.0 y `ingredients/*.yml` editados:** esos archivos no se tocan; las preparaciones nuevas de estaciones viejas
   deben llegar igual. Comprobar cómo se hizo en la 0.2.0 y la prueba que lo fija.
2. **Un plato que lleva otro plato con recipiente** (comida del guerrero, sándwich): cada recipiente vuelve una vez.
3. **Bebidas fuera de «Bebidas»:** la infusión de concentración es bebida, aunque esté con los alimentos RPG.
4. **Tónico chispa y salmón ahumado:** redstone, alga y hielo son ingredientes sin nutrición; el validador no debe quejarse.
5. **Ahumador apagado con carne dentro:** sin combustible espera y no pierde nada, igual que el horno.

### Task 1: Estaciones

**Files:** `model/StationKind.java`, `tools/cooking/estaciones.py`, `contenido.py` (`STATIONS`), pruebas de estaciones y de arte.

- [x] `StationKindTest`: `smoker` es `OVEN` y gasta combustible; `barrel` es `TIME`.
- [x] `SMOKER(Group.OVEN, Heat.NONE)` y `BARREL(Group.TIME, Heat.NONE)`, al final para no mover los ordinales.
- [x] Modelos apagado y encendido, y pieza que se mueve si la hay; lámina.
- [x] Pruebas en verde y commit.

### Task 2: Contenido y efectos

**Files:** `contenido.py`, `effects.yml`, YAML generados, pruebas con cifras fijas.

- [x] `BundledContentTest`: 69 comidas y bebidas; `FoodEffectTest`: cada una con su efecto y sus tres idiomas.
- [x] Quitar el límite `C1`; `NAMES` con los nombres nuevos; `EFFECTS` ampliado.
- [x] `CropMenusTest`: vuelve a exigir «usos» a todo cultivo menos a la reineta dorada, que espera a la parte C.
- [x] Commit.

### Task 3: Iconos

- [x] Un icono por ítem nuevo; mirar la lámina entera sobre el color de los menús. Commit.

### Task 4: Platos servidos

- [x] Un modelo por comida nueva; mirar la lámina. `ServedArtTest` lo exige. Commit.

### Task 5: Banco y cliente

- [x] 26.1.2: actualizar desde la 0.4.0; cocinar los 38 con bots; servir, comer y recoger cada uno; ahumador sin combustible.
- [ ] 26.3: láminas en el cliente, si está libre. QA y commit.
