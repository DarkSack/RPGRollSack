# RPGRoll Cooking: auditoría (fase 1, 2026-12-21)

Pide: Sack. Origen: encargo «RPGRoll Cooking» (agricultura, cocina, nutrición y progresión culinaria, inspirado en
Farmer's Delight, Cooking for Blockheads y Spice of Life, con todo original).

Leído en el código de `main` (9593b014). **Nada de esta auditoría se probó en un servidor.** El diseño va aparte, cuando
Sack elija enfoque.

## 1. Resumen

- No existe ningún módulo de cocina ni ningún registro de cultivos propios. Utilities-Farming está planeado (32
  elementos, fase 8) y no tiene código. Cooking sería el primero en necesitar cultivos nuevos.
- Sí existen la sed, la stamina, la temperatura corporal, los efectos, los contratos, el visor de recetas, la energía,
  los fluidos y las máquinas de recetas. Cooking los usa si están instalados y no los repite.
- El catálogo pedido suma unas 170 entradas: 28 cultivos, 19 estaciones, 17 grupos de utensilios, 22 ingredientes
  procesados y 76 alimentos. Algunas son familias («jugos», «salsas»), así que los ítems reales serán más. El coste
  principal es el arte, no el código.

## 2. Qué hay y cómo se usaría

| Pieza del encargo | Ya existe en | Uso desde Cooking |
|---|---|---|
| Recetario, «cómo se hace» y «para qué sirve» | RPGRoll-Recipes, por `RecipeSource` de la Lib | Publicar las recetas ahí. El libro de cocina propio muestra solo lo culinario |
| Ítems de cualquier módulo | `Things` (Lib) | Resolver y publicar `tipo:id`. Traders ya compra y vende por esta vía |
| Hidratación y stamina | Extras: `ExtrasAPI.needs().add(player, "thirst" / "stamina", n)` | Usarlas si Extras está. Sin Extras, Combat tiene su propia stamina interna |
| Resistencia ambiental | Extras (`temperature`, `thermal`) | Hay lectura pública de la temperatura; no se vio forma pública de modificarla. Puede pedir un gancho en Extras |
| Efectos temporales y atributos | Effects: `EffectsAPI.apply(id, target)`, con modificadores de atributo con clave propia | Efectos de comida como YAML de Effects. Sin Effects, pociones vanilla |
| Maná y poder mágico | `StatSource` (Lib) | Registrar una fuente. Core y Magic la suman solos |
| Estaciones | Crafting (`CustomStation`: ranuras, combustible, niveles) | Ver choque 2 |
| Calidad | Crafting (`CraftQuality`) y Ranching (`product-quality` en el PDC) | Leer la de Ranching como calidad del ingrediente. Ver choque 3 |
| Leche, huevos y carne | Ranching (`product-types` de cada especie) | Entradas de receta |
| Cocina, nevera, fregadero, encimera y alacena | Furniture (`kitchen.yml`), con almacén en encimera y nevera | Ver choque 4 |
| Estación del año | Seasons: `isSeasonAllowed(location, ids)` | Cultivos estacionales opcionales |
| Contratos y pedidos | Traders (`COOK`, `FARM`) sobre Quests (`COOK_ITEM`, `HARVEST_CROP`) | Ver choque 5 |
| Puestos de comida | Traders 0.7.1 (puestos de jugador), aprobada y sin programar | Esperar a esa versión |
| Economía | `VaultEconomy`, `Prices`, `SellValue` (Lib) | Tal cual |
| Automatización | Utilities: `UtilitiesApi.registerDevice`, con RE, inventario y depósitos | Cocina industrial como expansión con dispositivo propio. `registerMachine` y `registerRecipes` no valen: solo aceptan ítems de Utilities y vanilla sin modificar |
| Protecciones | `Protection` (Lib 1.1.16) | Exigir la 1.1.16 |
| Menús dibujados | `MenuSkin` (Lib) y generadores en Python de cada módulo | Obligatorio: cada menú lleva su fondo |

## 3. Choques con el encargo

1. **Quién es dueño de los cultivos.** El encargo pide reutilizar el registro agrícola de Utilities, y no existe. Además,
   Cooking tiene que funcionar sin Utilities. Propuesta: el registro vive en Cooking y Utilities-Farming, cuando se haga,
   lo usa. El contrato mínimo (qué cultivo hay en un bloque, si está maduro, cosechar) iría en la Lib, para que
   Machines, Workers y Traders también lo entiendan.
2. **Estaciones de Crafting.** Ya hacen «ingredientes + combustible + tiempo = resultado», pero Crafting es de pago y
   Cooking debe venderse solo. No puede ser dependencia obligatoria. Las estaciones de Cooking tienen que ser propias.
3. **Tres escalas de calidad.** Crafting tiene Tosca, Estándar, Fina, Maestra y Legendaria; Ranching, la suya. Cooking
   añade Común, Buena, Excelente, Gourmet y Legendaria. Se acepta una tercera, traducida desde las otras al entrar.
4. **Muebles y estaciones parecidos.** Furniture ya vende nevera, fregadero, cocina y encimera. Cooking necesita los suyos
   para no exigir Furniture. La cocina conectada puede leer además los almacenes de Furniture, con un gancho nuevo: hoy
   no tiene paquete `api`.
5. **Los objetivos no ven lo de Cooking.** `HARVEST_CROP` solo cuenta una lista fija de materiales vanilla y las bayas;
   `COOK_ITEM`, los hornos vanilla y las estaciones de Crafting. Hace falta que Traders escuche eventos de Cooking. Es un
   cambio en otro módulo.
6. **Doble hidratación.** Extras suma sed según el **material** consumido. Una bebida de Cooking hecha sobre una poción,
   una botella de miel o una sopa vanilla subiría la sed por Extras y otra vez por Cooking. El ítem base debe ser un
   material sin entrada en `restore`, con el componente de comida puesto encima.
7. **Granjas y trabajos ajenos.** Machines, Workers, los encantamientos de cosecha y el trabajo de granjero reconocen
   cultivos por material vanilla y edad. Si un tomate usa trigo como bloque base, esos módulos lo tratarían como trigo:
   cosecha equivocada y posible pérdida de la planta. El bloque base no puede ser un cultivo vanilla.
8. **Comidas banquete y porciones.** Repartir una comida entre jugadores exige guardar las porciones al servir cada una,
   también con un reinicio a mitad, para no duplicar.

## 4. Límites de Paper

- Sin mods en el cliente no hay bloques nuevos. Las opciones para un cultivo son un `ItemDisplay` por planta, como en
  Utilities y Furniture, o reutilizar estados de bloque vanilla que se ven iguales, redefinidos en el paquete.
- Una entidad por planta es el riesgo de rendimiento mayor: una granja de 1000 plantas serían 1000 entidades. No está
  medido. Los estados de bloque no cuestan entidades, pero son limitados y pueden chocar con ItemsAdder, Oraxen y Nexo,
  que usan la misma técnica. Hay que decidirlo con una prueba antes de dibujar las etapas.
- La API con la que compila el repositorio es la 26.1.1 y el servidor principal sigue en 26.1.2. Cooking debe compilar
  contra la 26.1.1 y probarse en 26.1.2 y 26.3.
- Bedrock: el resto de módulos nuevos se hace solo para Java por decisión de Sack (2026-11-16). El encargo pide Geyser y
  Floodgate, así que contradice esa decisión.

## 5. Lo que depende de otros

| Parte del encargo | Espera a |
|---|---|
| Sembrar y cosechar con máquinas | Utilities-Farming (fase 8), sin empezar |
| Transportar ingredientes | Utilities-Transport (fase 5), sin empezar |
| Almacenar y autocraftear | Utilities-Storage (fase 6), sin empezar |
| Cocinar con RE | Nada: `registerDevice` ya existe |
| Mejoras y fluidos nuevos (leche, aceite) en esa cocina | Cambios pequeños en la API de Utilities |
| Puestos de comida de jugadores | Traders 0.7.1, sin programar |
| Artifacts | No existe el módulo |

De la sección 12 del encargo, hoy solo se puede hacer «procesar y cocinar con energía».

## 6. Lo que no existe en ningún módulo

- Registro de cultivos con etapas, suelo, fertilizante, macetas, enrejados, árboles frutales y cruces.
- Categorías de nutrientes, historial de comidas y bono por variedad.
- Cocina conectada que lea despensas autorizadas.
- Porciones y banquetes compartidos.
- Conservación y caducidad.
- Experiencia culinaria. Crafting y Core tienen niveles propios de su sistema, no de cocina.
