# RPGRoll Cooking 0.6.0: calidad y progresión

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [x]`) syntax for tracking.

**Goal:** cocinar sube de nivel, cada plato tiene su maestría y lo que sale lleva una calidad que se nota al comerlo.

**Architecture:** el perfil del cocinero (`Chef`) vive en memoria mientras está conectado y en SQLite o MySQL siempre. Al encargar, la
estación guarda en el pedido lo que aporta el cocinero (`Hand`: puntos, prisa y experiencia), así que da igual que se vaya antes de que
se cocine. La calidad va en el PDC del ítem; Común no escribe nada, y todo lo que ya existe es Común.

**Tech Stack:** Java 25, Paper API 26.1.1, JUnit 5, Mockito, SQLite y MariaDB por JDBC, Python con Pillow.

**Spec:** `docs/superpowers/specs/2026-12-21-cooking-design.md` (§5.3, §6, §8, §11)

## Va en cuatro partes

| Parte | Trae |
|---|---|
| A | Base de datos, perfil, experiencia, niveles, maestría y el menú de perfil |
| B | Calidad de cosechas, ingredientes y platos, y lo que cambia al comer |
| C | Especialización, desbloqueos, recetarios y desafíos |
| D | Mortero portátil, bolsa de ingredientes, delantal y guantes |

## Global Constraints

- Cinco calidades: Común, Buena, Excelente, Gourmet y Legendaria. Cortes: 30, 55, 75 y 92.
- `puntos = 45 % ingredientes + 25 % nivel + 15 % estación y utensilio + 15 % maestría del plato`, más un azar de ±5.
- Multiplican valor nutritivo, duración y precio: ×1; ×1,1; ×1,25; ×1,4 y ×1,6.
- Niveles 1 a 50. Repetir lo mismo da cada vez menos, hasta un 25 %. Maestría de 5 rangos por plato. Especialización a nivel 15.
- La cosecha sale Común, Buena o Excelente.
- No hace falta el core. Ningún otro módulo cambia; la Lib solo gana clases nuevas.
- Textos en es, en y pt_BR. Todo menú nuevo, con fondo dibujado.

## Decisiones [Claude]

1. **La base de datos sube a la Lib** (`com.sack.rpgroll.common.storage`): Structures, Utilities y Traders llevan cada uno su copia, y la de
   Traders dice que suba cuando la necesite un cuarto módulo. Los otros tres no se tocan aquí. Cooking pasa a pedir la Lib nueva.
2. **El azar se tira una vez por pedido**, no por tanda: un pedido de 16 sale en una pila y no en cinco.
3. **Lo que aporta el cocinero se fija al encargar.** Un pedido de antes de actualizar vale como el de un principiante.
4. **La experiencia se da al acabar la tanda**, a quien la encargó, aunque no esté. Romper la estación a medias no da nada.
5. **Un ingrediente vale por su calidad** 20, 45, 65, 85 y 100. Los de Minecraft son Comunes; recipientes y agua no cuentan.
   Con lo Común y todo al máximo se llega a Excelente; Gourmet y Legendaria piden encadenar buenas preparaciones.
6. **Estación y utensilio:** sin utensilio, 60 de 100; con él, por su material: piedra 20, cobre 40, hierro 60, diamante 80, netherita 100.
7. **Se gasta primero lo que está antes en la mochila**, como hasta ahora: quien quiera guardar lo bueno, lo pone detrás.
8. **Sin perfil cargado** (la base no responde) se cocina igual, como un principiante, y la experiencia espera en memoria.
9. **Una base por servidor**, como en Traders.

## Review Focus

1. **Salir con un pedido en marcha:** la experiencia le llega al volver.
2. **Actualizar con estaciones llenas de la 0.5.0:** siguen cocinando y no se pierde ni un ítem.
3. **Ítems de antes y Comunes nuevos se apilan**, y valen en las mismas recetas, trueques de la mesa y contratos.
4. **La base cae o es de una versión más nueva:** se cocina igual, no se pisa nada y se avisa una vez.
5. **Entrar y salir muy rápido:** no se guarda un perfil vacío encima del bueno.

---

## Parte A: perfil, niveles y maestría

### Task A1: la base de datos en la Lib

**Files:** Create: `common/.../storage/{Database,Dialect,SqlWork,Schema}.java`; Test: `common/.../storage/DatabaseTest.java`; Modify:
`common/build.gradle.kts` (1.1.21, sqlite en pruebas), `common/src/main/resources/plugin.yml`.

**Produces:** `Database.open(String name, Dialect, String url, String user, String password, ClassLoader driver, List<Schema.Step> steps, Logger)`;
`<T> CompletableFuture<T> submit(SqlWork<T>)`; `close()`; `Schema.Step = Function<Dialect, List<String>>`, la versión es su posición;
`Dialect.shortText()`, `insertIgnore()`, `autoId()`.

- [x] Tests: crea las tablas y guarda la versión; añade solo los pasos que faltan y copia antes el archivo; una base más nueva no se abre;
  tras caer la conexión, el trabajo siguiente la reabre; cerrar espera lo pendiente; un trabajo tras cerrar falla sin lanzar.
- [x] Implementar sobre la copia de Traders. El driver de MariaDB se instancia con el `ClassLoader` del plugin: `DriverManager` no deja usar
  uno que la Lib no ve. Commit.

### Task A2: el cocinero

**Files:** Create: `cooking/.../chef/{Chef,ChefRules,ChefStore,ChefService}.java`, `resources/progression.yml`; Test: uno por clase.

**Produces:** `Chef` (`xp`, `recent`, `Map<String, Dish(cooked, best)>`, `marks`), `ChefRules.level(long xp)`, `ChefRules.rank(int cooked)`,
`ChefRules.gain(Recipe, int steps, Chef)`, `ChefService.view(Player) -> Optional<Chef>`, `cooked(UUID, Recipe, Quality, double bonus)`,
`join`, `quit`, `tick`, `close`.

- [x] `ChefRulesTest`: nivel 1 con 0, 50 como tope; repetir baja hasta el 25 % y variar lo recupera; más pasos dan más; rangos 0 a 5.
- [x] `ChefStoreTest` con SQLite de verdad: ida y vuelta, jugador nuevo, dos jugadores.
- [x] `ChefServiceTest`: gana al acabar; desconectado, se guarda y lo ve al volver; entrar y salir antes de cargar no pisa nada; la base
  caída no impide cocinar y lo ganado se guarda luego; sube de nivel y lo dice una vez.
- [x] Commit.

### Task A3: el pedido lleva al cocinero

**Files:** Modify: `station/{Order,Running,StationCodec,StationLogic,StationEnv,StationService}.java`.

**Produces:** `Hand(double points, double speed, double xp)` con `Hand.NONE = (0, 1, 1)`; `Order.hand()`; `Running.by()` y `hand()`;
`Env.finished(Running)`.

- [x] `StationCodecTest`: lee la versión 1 con `Hand.NONE`; escribe y lee la 2. `StationLogicTest`: avisa una vez por tanda guardada, nunca si
  se rompe o si el resultado no cabe todavía; la prisa acorta la tanda. Commit.

### Task A4: menú de perfil

- [x] `ProfileMenu` (fondo `profile`): nivel y barra, maestrías por página de más a menos, y cuánto falta. Botón en el principal y `/rpgcooking profile`.
  La receta de un plato dice su maestría. Láminas miradas. Commit.

## Parte B: calidad

### Task B1: la calidad de un ítem

**Produces:** `Quality` (corte, valor, factor), `Quality.of(double points)`, `Qualities.of(ItemStack)`, `Qualities.with(ItemStack, Quality)`.

- [x] Común no escribe nada y se apila con lo de antes; dos iguales se apilan; dos distintas no; el banquete conserva la suya al servirse por
  porciones y la fecha sigue siendo la última línea. Solo la llevan lo crudo, las preparaciones y lo que se come.
- [x] Lee la de Ranching (`rpgrollranching:product-quality`) y la de Crafting (`rpgroll:crafting_quality`), y `ItemMatcher` acepta como leche, huevo o carne los
  productos de Ranching. Commit.

### Task B2: la fórmula

- [x] `QualityMathTest`: los cuatro pesos por separado, media ponderada por cantidad sin recipientes, cortes exactos, principiante con todo Común
  siempre Común, tope con todo Común Excelente. `StationEnv.outputsOf` la pone; el subproducto sale Común. Commit.

### Task B3: comer y cosechar

- [x] Nutrientes, hambre (hasta 20) y duración por su factor. `SellValue` solo si `quality.yml` pone precio base. Cosecha por suelo, clima y agua, y el
  abono de calidad. La mesa de crafteo acepta cualquier calidad. Commit.

### Task B4: que se vea

- [x] Estrellas en la descripción; la estación dice la calidad que saldría y qué la subiría; menú de calidad con fondo. Commit.

## Parte C: especialización, desbloqueos y desafíos

- [x] Especialización a nivel 15 (panadería, parrilla, guisos, repostería, bebidas, campo): +25 % de experiencia y +5 puntos en lo suyo; campo, en la
  cosecha. La primera es gratis; cambiarla cuesta dinero con Vault.
- [x] `unlock:` en la receta (nivel, desafío o plato), y además al probarlo o con su recetario. Unos 40 platos abiertos; `progression.locks: false`
  lo abre todo. Lo ya cocinado o probado antes de actualizar queda abierto.
- [x] Doce desafíos en `challenges.yml`, calculados del perfil: platos distintos, veces un plato, platos de una calidad. Menú con fondo.

## Parte D: utensilios que se llevan

- [x] Mortero portátil: las recetas del mortero, en la mano, gastando usos. Bolsa: 9 pilas, solo comida; no cabe una en otra. Delantal: +15 % de
  experiencia. Guantes, en la otra mano: −20 % de tiempo con calor. Iconos, modelos, recetas de mesa y menús con fondo.
- [x] Banco 26.1.2 con bots, cliente 26.3, QA-0.6.0, versión 0.6.0.
