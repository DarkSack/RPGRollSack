# Utilities 4C-2 · Las nueve máquinas — plan

> **For agentic workers:** superpowers:executing-plans, en esta sesión. Pasos con `- [ ]`.

**Objetivo:** nueve máquinas nuevas en Machines, cada una con su papel, y las recetas que cierran la cadena hasta T5.
**Spec:** `docs/superpowers/specs/2026-12-12-utilities-fase4c-design.md` (5.3 a 5.9). Base: f887ed77.
**Arquitectura:** cada máquina es un `blocks/<id>.yml`. La base gana dos `import`, la clave `recycle:` y elegir receta con
el reloj cuando unos mismos ingredientes dan varias cosas.

## Reglas

- Nada de `common/`, `recipes/` ni `machines/`. Sin tablas nuevas. Textos en es, en y pt_BR.
- `max-yield-per-raw` 4, también por la cadena entera (prueba). Ninguna vuelta con ganancia.
- Compilar no se pregunta (regla de Sack, 2026-12-23). El menú de cada máquina lleva fondo dibujado (regla del 2026-12-21).

## Decisiones tomadas al planificar

1. **Elegir receta.** Una piedra da muchas cosas en el cortapiedras y las máquinas solo hacían la primera. El reloj del
   menú, que ya elegía entre las recetas sin ítems, recorre también las que gastan lo mismo que hay dentro. Clic
   izquierdo, la siguiente; derecho, la anterior. Lo elegido vale mientras entren esos ingredientes; con otros, la primera.
2. **La recicladora devuelve sobre la receta más barata**, no solo la de mesa: una placa cuesta 2 lingotes en la mesa y 1 en
   la prensa; devolver el 50 % de la mesa más la chatarra sería ganancia. De cada ingrediente cuenta lo mínimo que gasta
   cualquier receta que haga la pieza. Así producir y reciclar pierde siempre.
3. **`gain` mira la chatarra, no lo devuelto.** Lo devuelto ya está acotado por el punto 2; la cota de `GainCheck` (cada
   ingrediente como si los demás fueran gratis) rechazaría la carcasa básica sin haber ganancia. `return-percent`, de 0 a 75.
4. Una unidad de `scrap` por pieza, y nueve hacen un polvo de hierro.
5. Las recetas de la recicladora salen en el recetario; las importadas, no.

## Tareas

### 1. Imports y elección (base)
Archivos: `recipe/VanillaStonecutting.java` (nuevo), `recipe/RecipesConfig.java`, `recipe/MachineRecipes.java`,
`machine/MachineType.java`, `gui/MachineMenu.java`, `UtilitiesPlugin.java`, lang ×3 y sus pruebas.
- [x] `VanillaStonecutting.read(Iterator<Recipe>)`: `cut_<entrada>_<salida>`, solo `minecraft` y sin datos.
- [x] Un import puede traer varias recetas con los mismos ingredientes; las propias del archivo siguen mandando.
- [x] `MachineType.options(d)`, `picked(d)`, `pick(d, paso)`; `start` respeta la elegida.
- [x] `decompression` y `stonecutting` en `recipeImports()`.

### 2. Recicladora (base)
Archivos: `block/BlockFile.java`, `recipe/RecipesConfig.java`, `recipe/MachineRecipes.java`, `recipe/RecipeItems.java`,
`machine/MachineType.java`, lang ×3.
- [x] `recycle: {return-percent: 50, scrap: 1, items: [...]}` da `<máquina>/recycle_<pieza>`. Motivo de aviso: `recycle`.
- [x] Pruebas: mitad hacia abajo, receta más barata, pieza sin receta de mesa, nada que devolver, límites, `gain`.
- [x] Una pieza renombrada o con encantamientos no entra (`isSimilar` con la limpia).

### 3. Las nueve máquinas y las recetas de T4 y T5 (Machines y base)
- [x] Nueve archivos con su cabecera; recetas nuevas en `furnace_electric`, `compactor`, `recipes.yml` y los cuatro
  dispositivos. `WAITING_FOR_4C2` se vacía: lo que hace una máquina lo comprueba la prueba de Machines.
- [x] Pruebas: todo lo de serie sin avisos, todo se puede fabricar desde cero, tope de 4 por la cadena, reciclar pierde.

### 4. Arte
- [x] 18 modelos en `utilities-machines/art/maquinas.py` y nueve fondos en `utilities/art/fase3/fondos.py`. Vistas previas a Sack.

### 5. Banco, documentos y cierre
- [x] Banco con copia del de la 4C-1: actualizar sin perder nada, cadena hasta T5, recicladora, cortadora, 100 máquinas con
  MSPT. FEATURES, BALANCE, QA, CHANGELOG, DEVELOPMENT_STATUS y ARCHITECTURE. Commit y push.

## Foco de la revisión

- Elegir una receta y que cambie lo que hay en la entrada, o que un datapack la quite.
- Reciclar una pieza cuya receta cambió el dueño, o cuya receta de mesa se omitió.
- Una salida de la recicladora con más clases que ranuras.
- Un `blocks/` de la 4C-1 ya instalado sin las claves nuevas.
