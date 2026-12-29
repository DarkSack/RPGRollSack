# RPGRoll Cooking 0.5.0, parte D: conservación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** la comida puede pasarse, si el dueño del servidor lo enciende; lo pasado no se come ni se cocina, y sirve de compost.

**Architecture:** el ítem guarda el día en que se hizo. `Freshness` pone esa fecha y dice cuántos días quedan; se llega a ella por
`Kitchen.Items`, que ya usan estaciones, cultivos y comandos. `ItemMatcher` trata lo pasado como `spoiled_food`.

**Tech Stack:** Java 25, Paper API 26.1.1, JUnit 5, Mockito.

**Spec:** `docs/superpowers/specs/2026-12-21-cooking-design.md` (§7.6)

## Global Constraints

- Apagada de fábrica, y apagada no cambia nada: ni fecha, ni lore, ni pilas separadas.
- Días de juego. Crudo, 5; plato, 10; refrigerador, ×4; conservas, secos y curados, siempre.
- Lo pasado no envenena: sirve de compost. Solo los ítems de Cooking; la comida de Minecraft no caduca.

## Decisiones [Claude]

1. **Qué dura siempre:** preparaciones en tarro o botella, y las del secadero, pila, ahumador, barril y molino; granos, especias, polvos
   y tostados; y las raciones de explorador y de minero. `keeps: always` o `keeps: <días>` en el YAML manda.
2. **Hogaza, pastel y galletas** duran siempre: con `vanilla-foods: hard` se cambian en la mesa por los de Minecraft, y la mesa exige
   un ítem idéntico al de la receta.
3. **Lo que ya existía** al encenderla no lleva fecha y no caduca. Los iconos de los menús tampoco llevan.
4. **El refrigerador** conserva lo que se deja en sus salidas. Como despensa llega con la 0.6.0.
5. **Lo encargado a una estación** ya está pagado: si se pasa en la cola, se cocina igual.

## Review Focus

1. **Encender y apagar:** apagada, un ítem con fecha vuelve a comerse y a cocinarse.
2. **`/time set 0`** hace retroceder el día: nada se pasa de golpe ni da error.
3. **Plato pasado servido en una mesa:** no se come, y se recoge.
4. **Compost con un plato pasado:** devuelve el plato.
5. **Banquete empezado y con fecha:** conserva las dos líneas de su descripción.

### Task 1: Fecha y caducidad

- [ ] `FreshnessTest`: vida de cada tipo, días que quedan, reloj hacia atrás, refrigerador, apagada.
- [ ] `ItemMatcherTest`: lo pasado es `spoiled_food`. `ContentParserTest`: `keeps`. `StationServiceTest`: el refrigerador y lo encargado.
- [ ] `Freshness`, `Kitchen.Items`, `keeps`, `config.yml`, textos. Commit.

### Task 2: Banco

- [ ] 26.1.2 encendida: cosechar y cocinar con fecha, pasar los días, no comer, no cocinar, compost con recipiente, refrigerador; apagarla
  con `/rpgcooking reload`. QA y commit.
