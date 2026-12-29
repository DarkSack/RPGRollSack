# RPGRoll Cooking: diseño (2026-12-21)

Pide: Sack. Origen: encargo «RPGRoll Cooking» del 2026-12-21. Auditoría: `2026-12-21-cooking-auditoria.md`. Recetas y
cultivos, uno por uno: `2026-12-21-cooking-catalogo.md`.

Estado: **aprobado por Sack el 2026-12-21**. No hay código todavía. Lo marcado **[Claude]** es propuesta de Claude.

Decisiones de Sack (2026-12-21):
- **Enfoque A**: una base que funciona sola y una expansión industrial.
- **Recetas muy elaboradas**, mezcla de Pam's HarvestCraft y Rustic: para un pan hay que hacer antes la harina y la sal,
  combinarlas y cocinar.
- **Todas las GUI dibujadas por Claude**, sin excepción. El fondo de cada menú se dibuja en la misma versión que el menú,
  nunca después; un menú sin fondo propio no está terminado.

## 1. Intención

Que cocinar en RPGRoll sea un oficio: se cultiva, se procesa, se combina y se cocina, y cada paso se nota en el
resultado. Se vende en la tienda y va en Sackito.

**Objetivos**
- Cadenas de verdad: cada plato se remonta a cultivos y materias primas, con ingredientes intermedios que se comparten.
- Que lo largo no sea tedioso: tandas, estaciones que trabajan solas y un libro que dice qué falta.
- Que cocinar compense siempre más que comer lo crudo.
- Contenido ampliable en YAML, sin tocar código.
- Reutilizar sed, stamina, efectos, contratos, energía y recetario de los módulos que ya existen.

**Antiobjetivos** (aunque funcione, sería un fallo si…)
- hay que memorizar recetas o salir del juego para saber el siguiente paso;
- una cadena devuelve más de lo que gastó;
- un reinicio, un chunk descargado o un segundo jugador duplica o pierde comida;
- una granja grande tira los TPS;
- exige el core, Extras, Utilities u otro módulo de pago para cocinar;
- castiga al jugador por comer siempre lo mismo;
- copia nombres propios, texturas o modelos de los mods en los que se inspira;
- un menú sale sin fondo dibujado.

**Fuera de alcance:** Bedrock (decisión de Sack del 2026-11-16; el encargo lo pide y queda para después), bebidas
alcohólicas **[Claude]** y Artifacts, que no existe.

## 2. Enfoques

| Enfoque | Gana | Cuesta |
|---|---|---|
| **A · Base y expansión industrial (elegido por Sack)** | La base se vende sola. Quien no tiene Utilities no paga lo que no puede usar. Mismo modelo que Utilities y Machines | Dos jars y dos fichas |
| B · Un solo plugin con Utilities opcional | Una compra | Parte del precio es inútil sin Utilities |
| C · Cocina y agricultura separadas | Se vende la agricultura suelta | Cocinar sin cultivos pierde mucho y se solapa con Utilities-Farming |

## 3. Productos y arquitectura

| Módulo Gradle | Plugin | `depend` | `softdepend` |
|---|---|---|---|
| `cooking` | RPGRoll-Cooking | RPGRoll-Lib (1.1.16 o la que lleve el contrato de cultivos, §5.6) | Extras, Effects, Seasons, Ranching, Furniture, Recipes, Quests, Traders, Vault, PlaceholderAPI, WorldGuard, SackResourcePack |
| `cooking-industrial` | RPGRoll-Cooking-Industrial | RPGRoll-Lib, RPGRoll-Cooking, RPGRoll-Utilities | SackResourcePack |

- Paquete `com.sack.rpgroll.cooking`, namespace de ítems y modelos `rpgroll_cooking`, tipo `rpgcooking` en `Things`. Así
  `rpgcooking:beef_taco` funciona en `/dar`, en Traders y en las recetas, como en el ejemplo del encargo.
- Compila contra Paper 26.1.1, como el resto. Se prueba en 26.1.2 y 26.3.
- Licencia embebida en cada jar; slugs `cooking` y `cooking-industrial`.
- Cada integración vive en su propia clase puente. La comprobación de si el otro plugin está no puede ir en la clase que
  usa sus tipos (lección de NPCs 1.1.10).

### 3.1 Servicios

| Servicio | Hace |
|---|---|
| `CropRegistry`, `CropService` | Definiciones, crecimiento, suelo, cosecha y cultivos colocados |
| `CropAdapter` | Contrato público de cultivos (§5.6) |
| `IngredientRegistry`, `FoodRegistry` | Ítems de `ingredients/` y `foods/`; listas como «cualquier fruta» |
| `CookingRecipeRegistry` | Recetas, validación, cadenas y coste en pasos |
| `CookingStationService` | Estaciones colocadas, proceso y utensilios |
| `NutritionService` | Nutrientes, historial, variedad y bonos |
| `FoodQualityService` | Calidad de ingrediente y de plato |
| `CulinaryProgressionService` | Experiencia, especialización, maestría y desbloqueos |
| `KitchenNetworkService` | Cocina conectada, reserva de ingredientes y pedidos en cadena |
| `FoodEffectAdapter` | Sed, stamina, efectos y maná, o su alternativa vanilla |
| `UtilitiesAutomationAdapter` | Solo en `cooking-industrial` |

## 4. Recetas elaboradas

Es el centro del plugin. El catálogo tiene **174 recetas: 76 alimentos y 98 preparaciones**. La mediana es de 8
preparaciones distintas por alimento. Los extremos son el jugo (1) y el banquete legendario (50).

### 4.1 Ejemplo: el pan

```text
Agua ×3 ───────────── Pila de evaporación ── Sal ×4
Trigo ×2 ──────────── Molino ─────────────── Harina ×2  (+ salvado)
Harina + agua + fruta Fermentador ────────── Masa madre ×2
4 harina + agua + sal + masa madre ── Batidora (rodillo) ── Masa de pan ×2
Masa de pan ×2 ────── Fermentador ────────── Masa levada ×2
Masa levada ───────── Horno (molde) ──────── Hogaza
Hogaza ────────────── Tabla (cuchillo) ───── Rebanada ×4
Rebanada ×2 ───────── Sartén (espátula) ──── Tostada ×2
Tostada ───────────── Mortero ────────────── Pan rallado ×2
```

La hogaza son 6 pasos y unos 9 minutos la primera vez. La segunda es más corta: sobran sal y masa madre. La
hamburguesa suma pan enriquecido, carne empanada con ese pan rallado, queso curado, lechuga y mayonesa: 24 pasos.

Otras cadenas completas, en el catálogo:
- **Maíz:** mazorca, granos y hoja; cal de calcita; nixtamal; masa; tortilla; totopos. La hoja envuelve los tamales.
- **Leche:** crema, mantequilla, cuajada, queso fresco y queso curado.
- **Cacao:** fermentar, tostar, moler y hacer chocolate.
- **Café y té:** secar o marchitar, tostar, moler e infusionar.
- **Soja:** fermentar la pasta y curarla en barril hasta la salsa.
- **Embutido:** curar con sal y ahumar.

### 4.2 Reglas para que no canse [Claude]

1. **Tandas.** Una preparación básica suele dar más de una unidad. Cada estación acepta hasta 16 tandas en cola.
2. **Sin vigilar.** La estación termina sola y guarda el resultado. Quemar la comida existe, pero viene apagado.
3. **Un solo paso por estación.** Como mucho 6 ingredientes por receta.
4. **Intermedios compartidos.** Los 98 se usan en algo; el validador rechaza los huérfanos.
5. **Nada se tira.** El salvado y la hoja de maíz salen como subproducto y tienen uso.
6. **El libro guía.** En cualquier plato muestra el árbol hasta lo crudo, con lo que ya tienes en verde, y «Siguiente
   paso» marca qué hacer y en qué estación.
7. **Cocina conectada.** Más adelante, «Preparar todo» encarga la cadena entera a las estaciones cercanas (§9).
8. **Recipientes de vuelta.** Tarros, botellas, cuencos, platos, tazas y vasos se devuelven al comer o al usar el contenido.

### 4.3 El valor sale del trabajo [Claude]

Equilibrar a mano 174 recetas no se sostiene. El plugin calcula el valor nutritivo y el de venta:

`valor = suma de lo crudo por ración × (1 + 0,12 × pasos, con tope de 3)`

- Cada receta puede fijar los suyos en YAML; lo escrito manda.
- `/rpgcooking validate` avisa si un plato vale menos que comer sus ingredientes por separado.
- El valor de venta se publica con `SellValue`. Traders sigue mandando en sus precios.

### 4.4 Formato

```yaml
id: beef_taco
station: prep
ingredients:
  - {item: "rpgcooking:corn_tortilla", amount: 2}
  - {item: "rpgcooking:grilled_steak"}
  - {item: "rpgcooking:chopped_onion"}
  - {item: "rpgcooking:cilantro"}
  - {any: ["rpgcooking:red_salsa", "rpgcooking:adobo"]}   # alternativas
output: {item: "rpgcooking:beef_taco", amount: 2}
duration_ticks: 80
heat: none            # none, low, medium, high
utensil: null         # se gasta 1 de durabilidad, no se consume
byproduct: null       # {item, amount, chance}
unlock: null          # nivel, desafío o receta previa
nutrition: auto       # o {protein: 4, carbohydrates: 3, vegetables: 1}
```

- `item` admite `minecraft:`, `rpgcooking:` y cualquier tipo de `Things` (Items, Fishing…). `tag:` admite las listas de
  `ingredients/_tags.yml`.
- Un ítem vanilla vale solo si no está modificado. Uno de otro plugin solo vale si se identifica con seguridad.
- «Agua» y «leche» son medidas: el cubo da 3 y devuelve el cubo. La botella de agua da 1.

### 4.5 Sin bucles infinitos

Al cargar y en `/rpgcooking validate` se comprueba: que todo ingrediente exista, que no haya ciclos y que ninguna vuelta,
contando las recetas de horno y de mesa del servidor, devuelva más de lo que gasta. La idea es la de `GainCheck` de
Utilities, reimplementada porque la base no puede depender de él y porque aquel no ve la mesa de crafteo. Una receta que
falla se omite y sale en el log con su motivo. El agua es gratis, como en vanilla: la sal cuesta tiempo, no recursos.

### 4.6 Las comidas de Minecraft [Claude, conviene que Sack lo mire]

`vanilla-foods` en `config.yml`:
- `keep` (de fábrica): el pan, el pastel y las galletas vanilla se siguen haciendo igual, valen poco y no suman variedad.
- `hard`: se quitan esas recetas de la mesa y solo se llega a ellas por cocina. Un pan obliga a hacer harina y sal.

Para Sackito propongo `hard`, que es lo que pediste. De fábrica no, porque cambiaría el servidor de quien solo prueba el
plugin. Se quitan y restauran sin perder recetas tras un `/minecraft:reload` (fallo ya visto en Utilities).

## 5. Cultivos

37 cultivos: los 28 del encargo, con las hierbas y especias desglosadas en cilantro, albahaca, orégano, pimienta, comino y
jengibre y los mágicos en dos, más **avena, aguacate, aceituna y soja** [Claude]. Estos cuatro no estaban y hacen falta
para la avena, el guacamole, el aceite y la salsa de soja. Trigo, papa, zanahoria y cacao son los de Minecraft.

### 5.1 Cómo se ven, y la prueba previa

Dos técnicas posibles:

| Técnica | Gana | Riesgo |
|---|---|---|
| Estados de bloque vanilla redefinidos en el paquete | Sin entidades. Items ya lo hace con las menas | Estados limitados; puede chocar con ItemsAdder, Oraxen y Nexo |
| Un `ItemDisplay` por planta | Sin límite de cultivos | Una entidad por planta |

**Antes de dibujar nada** se prueban las dos con 1000 y 5000 plantas en Paper 26.3 y en el cliente. Criterio: 5000 plantas
cargadas no suman más de 1 ms de media por tick, y el cliente no pierde más del 10 % de FPS frente a trigo. Preferida: los
estados de bloque, con el display como reserva configurable. Si ninguna cumple, se para y se le consulta a Sack.

El bloque base **nunca es un cultivo vanilla**: Machines, Workers, los encantamientos y el trabajo de granjero lo
cosecharían como trigo.

### 5.2 Crecimiento

- 4 etapas visibles más la madura. Árboles: brote, joven y adulto, con fruta que vuelve a salir. La forma de cada
  cultivo está en el catálogo.
- Se guarda la hora en que entró en la etapa. Al cargar el chunk se calcula lo crecido fuera, con tope configurable (de
  fábrica, 2 horas). No hay una tarea por planta: se revisan por lotes con un presupuesto de tiempo por tick.
- Velocidad = base × clima × agua × suelo × estación. Fuera de su clima crece a la mitad; no se muere.

### 5.3 Suelo y calidad

- Suelo: pobre, normal, rico y excelente. Baja al cosechar y sube con compost y fertilizante. Rotar cultivos gasta menos.
- Compost: se hace con salvado, restos y comida pasada. Fertilizantes: de crecimiento, de rendimiento y de calidad.
- La cosecha sale Común, Buena o Excelente según suelo, clima y agua. Solo tres, para no llenar el inventario de pilas
  sueltas.
- Semillas: cada planta madura devuelve al menos una. La primera se consigue rompiendo la hierba u hojas de su clima, en
  cofres o en Traders. Fresa y uva se replantan solas.

### 5.4 Agricultura avanzada

Macetas, enrejados, árboles frutales, invernadero y cruces. Cada una se activa o apaga en `config.yml`.
- **Invernadero:** recinto cerrado de cristal de hasta 9×9×6, comprobado al poner su controlador y al romper un bloque.
  Dentro no cuentan clima ni estación.
- **Cruces:** dos plantas maduras vecinas pueden dar una semilla distinta, según `crops/_crosses.yml`. Apagado de fábrica.
- **Estaciones del año:** solo con Seasons. Apagado de fábrica.

### 5.5 Dónde se guardan

En el PDC del chunk, no en la base de datos: el bloque y sus datos se guardan juntos y un mundo restaurado de una copia
queda coherente. Lo mismo vale para las estaciones y despensas.

### 5.6 Contrato en la Lib

Interfaz pequeña `common.crop.CropAdapter`: qué cultivo hay en un bloque, si está maduro y cosecharlo en nombre de alguien
con replantado. La registra Cooking. Más adelante la leen Machines, Workers, Traders y Utilities-Farming, que **no hará
otro registro**. Pide una versión nueva de la Lib: permiso aparte de Sack.

## 6. Estaciones y utensilios

Las 19 del encargo más dos **[Claude]**: la **pila de evaporación** (sal) y el **secadero** (chile, café, té, fruta).

| Grupo | Estaciones | Calor |
|---|---|---|
| A mano, con clics | Tabla, mortero, batidora, mesa de preparación, mesa de banquetes | — |
| Con fuego debajo | Olla, sartén, parrilla | Bajo, medio o alto |
| Con combustible | Horno culinario, ahumador | Medio o alto |
| Solas, con tiempo | Molino, prensa, pila de evaporación, secadero, fermentador, barril, refrigerador | — |
| Servicio | Fregadero (agua), despensa, libro de cocina | — |
| Expansión | Cocina industrial | RE |

- **Calor virtual:** fogata encendida, bajo; horno vanilla encendido o magma, medio; lava o cocina de Furniture encendida,
  alto. Se configura en `stations/_heat.yml`. Con más calor del pedido funciona; con menos, no.
- La pila de evaporación va el doble de rápido al sol o sobre calor. El molino gira solo; a mano va más rápido.
- **Uso:** clic izquierdo o derecho abre el menú, con la lista de lo que se puede hacer ahora mismo. En la tabla y el
  mortero, un clic con el ingrediente en la mano hace el paso sin menú. Nada de uso diario pide Mayús ni escribir.
- Sin inventario vanilla detrás: tolvas y otros plugins no la ven, así que no pueden duplicar.
- Romperla suelta todo su contenido. Se protege con `Protection` al poner, romper y abrir.
- Los ingredientes se gastan **al empezar** cada tanda y quedan escritos en la estación; el resultado se entrega al
  terminar. Si el resultado no cabe, espera.

**Utensilios:** cuchillo (piedra, cobre, hierro, diamante y netherita), cucharón, espátula, rodillo, molde, bandeja,
brocheta y mortero portátil. Se gastan. Un material mejor dura más y acelera el paso. Recipientes: tarro, botella, cuenco,
plato, taza, vaso y bandeja de banquete. Bolsa de ingredientes: guarda 9 pilas, solo comida. Delantal: más experiencia
culinaria. Guantes: menos tiempo en estaciones con calor.

## 7. Comida, nutrición y efectos

### 7.1 El ítem

Material vanilla con `item_model`, y los componentes de comida, consumo y resto puestos encima. El material base
debe cumplir: sin receta ni venta a aldeanos, sin uso como combustible y **sin entrada en `restore` de Extras**, para no
sumar la sed dos veces. Una guarda como `VanillaGuardListener` impide gastarlo en recetas ajenas.

En el PDC: id y calidad. Dos platos iguales con la misma calidad se apilan.

### 7.2 Nutrientes

Cinco barras de 0 a 100: proteínas, carbohidratos, grasas, frutas y vegetales. La hidratación es la sed de Extras; sin
Extras es una sexta barra propia. Bajan con el hambre gastada, no con el tiempo conectado.

- **Equilibrada** (las cinco sobre 40): regeneración algo mejor y 10 % menos de gasto de hambre.
- **Excelente** (las cinco sobre 75): además, +5 % de velocidad de minado y de ataque.
- **Baja:** sin castigo de fábrica. `nutrition.penalties: false` se puede cambiar.

### 7.3 Variedad

- **Racha:** cuenta los platos distintos entre los últimos 20. Con 8, 12 y 16 hay un bono creciente de experiencia culinaria y
  duración de efectos. Repetir no resta.
- **Descubrimientos:** la primera vez que pruebas un plato cuenta para siempre. Con 10, 25, 45 y 70 platos ganas medio
  corazón, hasta 2 corazones. Queda en la colección.

### 7.4 Efectos

| Tipo | Con el módulo | Sin él |
|---|---|---|
| Sed y stamina | `ExtrasAPI.needs().add` | Sed propia; la stamina no se da |
| Efecto temporal con nombre | `EffectsAPI.apply`, con efectos YAML que trae Cooking | Poción vanilla equivalente |
| Maná y poder mágico | `StatSource` de la Lib | No se da |
| Resistencia al frío o al calor | Condición de Extras | Resistencia al fuego o inmunidad a congelarse |

Solo un efecto de comida y uno de bebida a la vez; el nuevo reemplaza al anterior. Los atributos usan **una** clave propia
por atributo, así nada se suma dos veces. Combat y Magic no se tocan: leen esos valores solos. Resistencia al calor con
Extras necesita un gancho nuevo allí si las condiciones no bastan; se comprueba en la fase 5.

### 7.5 Banquetes

Se colocan en la mesa o en el suelo. Tienen de 6 a 12 porciones y cada jugador toma una por banquete. La porción se descuenta y
se guarda antes de darla. Comer juntos (3 jugadores a menos de 8 bloques) alarga el efecto un 25 %. El modelo cambia al
vaciarse: lleno, medio y restos.

### 7.6 Conservación

Apagada de fábrica, porque la fecha separa las pilas. Encendida, la comida guarda el día en que se hizo, no la hora. Lo
crudo dura 5 días de juego; el plato, 10; en refrigerador, ×4; conservas, secos y curados, siempre. Lo pasado no
envenena: sirve de compost.

## 8. Calidad y progresión

Cinco calidades: Común, Buena, Excelente, Gourmet y Legendaria.

`puntos = 45 % ingredientes + 25 % nivel + 15 % estación y utensilio + 15 % maestría del plato`, más un azar de ±5.
Cortes: 30, 55, 75 y 92. La media de ingredientes se pondera por cantidad.

- Mejora valor nutritivo, duración y precio: ×1; ×1,1; ×1,25; ×1,4 y ×1,6.
- La calidad de Ranching (leche, huevo, carne) y la de Crafting se traducen al entrar. Cooking no cambia la suya.
- **Niveles** 1 a 50 por cocinar; más pasos dan más experiencia. Cocinar siempre lo mismo da cada vez menos, hasta un 25 %.
- **Especialización** a nivel 15: panadería, parrilla, guisos, repostería, bebidas o campo. Se cambia pagando.
- **Maestría** por plato, 5 rangos.
- **Desbloqueos:** todas las preparaciones y unos 40 platos desde el principio. El resto, por nivel, desafío, recetario de
  Traders o al probar el plato. `progression.locks: false` lo abre todo.
- La experiencia es del jugador y no exige el core. Con el core, un gancho opcional da experiencia de granjero.

Perfil, historial y maestría van en SQLite o MySQL, con migraciones, como en Utilities y Traders.

## 9. Cocina conectada y restaurantes

- **Cocina:** estaciones, despensas, refrigeradores y encimeras que se tocan, hasta 64 bloques. La mesa de preparación y el libro
  ven los ingredientes de todas las despensas con acceso. Leer los muebles de Furniture necesita un gancho allí.
- **Acceso:** dueño, personas de confianza o pública. Además manda `Protection`.
- **Preparar todo:** eliges un plato; la cocina reserva lo crudo, ordena los pasos y los reparte. Cancelar devuelve lo no
  gastado. Dos pedidos nunca reservan lo mismo.
- **Restaurante:** una cocina con carta, mesas y precios. El cliente pide en el menú y paga; el dinero queda retenido
  hasta la entrega y se devuelve si caduca. Usa `VaultEconomy`.
- **Contratos:** con Traders y Quests, por sus tipos `COOK` y `FARM`. Traders tiene que escuchar `DishCookedEvent` y
  `CropHarvestedEvent`. **Puestos:** los de Traders 0.7.1, cuando existan; Cooking no hace otros.
- **Concursos:** plato y plazo los pone un administrador; gana la mejor calidad y desempata la hora de entrega.

## 10. RPGRoll-Cooking-Industrial

Una **cocina industrial** con RE que ejecuta las mismas recetas de Cooking, sin copiarlas, más molino, prensa y horno
eléctricos.

**Corrección a la auditoría:** `registerMachine` y `registerRecipes` no sirven tal cual. Las recetas de máquina de Utilities solo
aceptan sus ítems y los vanilla sin modificar, y no hay forma de registrar un fluido desde fuera. Se usa
`registerDevice`, que sí da energía, inventario, depósitos y tick propios. Dos cosas piden cambios pequeños en Utilities,
con permiso aparte:
- leer las mejoras de velocidad, eficiencia y paralelo desde un dispositivo ajeno;
- registrar fluidos (leche, aceite) desde una expansión.

Reglas: la automática cocina como máximo en calidad Excelente y da la cuarta parte de experiencia; Gourmet y Legendaria
son del cocinero **[Claude]**. Sembrar, transportar, almacenar y autocraftear llegan con Utilities-Farming, Transport y
Storage. No se hace nada paralelo.

**Hecho en la 0.9.0:** módulo `cooking-industrial`, sobre `WorkMachine`, que ya da el menú, las caras y las mejoras. De Utilities hicieron falta la
leche como fluido y que `push` sacara solo lo terminado. Lo que no hace y lo probado está en `docs/cooking/QA-0.9.0.md`.

## 11. Menús, modelos y arte

- **Menús** (todos con fondo dibujado, en el jar, con `menus.pack: auto`): principal, libro, árbol de receta, perfil, nutrición,
  historial y colección, ingredientes, calidad, cocina conectada, pedido en cadena, despensa, refrigerador, banquete,
  restaurante (carta, pedido y gestión), concurso, administración y editor. Las estaciones comparten seis fondos: mano,
  fuego, horno, tiempo, prensa y banquete. Cada versión siguiente dibuja los suyos.
- **Arte:** unos 98 ingredientes, 76 platos, 37 cosechas con sus semillas, unas 185 etapas de cultivo, 21 estaciones con
  estado encendido y unos 25 utensilios y recipientes. Son alrededor de 500 piezas, todas originales.
- Ingredientes en 2D; platos servidos, estaciones y banquetes en 3D. Vanilla+ de 16 píxeles, con toque RPG.
- Generado por código en `tools/cooking/`. Sack aprueba el estilo con una lámina de 12 piezas antes de hacer el resto.
- Sin el paquete cargado, los menús salen de cofre y cada ítem usa un modelo vanilla parecido (`fallback`), con su nombre.

## 12. Configuración y comandos

Archivos: `config.yml`, `nutrition.yml`, `progression.yml`, `quality.yml`, `preservation.yml`, `gui.yml`, `crops/`,
`ingredients/`, `foods/`, `recipes/`, `stations/`, `utensils/`, `models/` y `lang/` (es, en, pt_BR; el encargo dice
`locales/`, pero todo RPGRoll usa `lang/`). `automation.yml` va en la expansión. Un archivo por cultivo, plato y estación;
las preparaciones, agrupadas por estación. Una actualización no pisa lo editado.

| Comando | Hace | Permiso |
|---|---|---|
| `/rpgcooking` y `/cocina` | Menú principal | `rpgcooking.use` |
| `recipes`, `nutrition`, `profile`, `kitchen` | Su menú | `rpgcooking.use` |
| `recipe <id>` | Árbol de esa receta | `rpgcooking.use` |
| `admin`, `give`, `validate`, `reload` | Administración | `rpgcooking.admin` |

Todo lo del jugador se alcanza además con clics desde el menú y el libro.

## 13. Integraciones

| Con | Cómo | Cambia el otro módulo |
|---|---|---|
| Recipes | `RecipeSource` | No |
| Extras, Effects, Magic | §7.4 | Quizá Extras (temperatura) |
| Ranching | Lee su calidad; sus productos valen como leche, huevo y carne | No |
| Seasons | Estación actual | No |
| Traders | Vende y compra por `Things`; contratos por eventos | Sí, dos eventos |
| Furniture | Almacenes en la cocina conectada | Sí, una API de lectura |
| Machines, Workers | Cosechar por `CropAdapter` | Sí, más adelante |
| Mobs, Dungeons, Structures | Ingredientes y recetarios como botín | No, por `Things` donde lo admitan |
| ItemsAdder, Oraxen, Nexo | Sus ítems como ingrediente | No |
| WorldGuard, LuckPerms, Vault | `Protection`, permisos y dinero | No |

Ningún cambio en otro módulo se hace sin permiso aparte. Sin ese cambio, solo falta esa integración.

## 14. Pruebas

- **Unitarias:** cadenas, bucles, coste, calidad, nutrición, variedad, suelo, crecimiento fuera de línea, reservas y
  migraciones. Una prueba carga todo el contenido y falla si hay un huérfano, un id roto o un plato sin modelo.
- **Banco Docker con bots,** en 26.1.2 y 26.3: cada estación, reinicio a mitad de cocción, corte brusco, chunk descargado,
  dos jugadores en la misma estación y en el mismo banquete, SQLite y MariaDB, con y sin cada módulo opcional.
- **Carga:** 5000 cultivos y 300 estaciones activas, con cifras de MSPT anotadas.
- **Cliente real 26.3:** menús, etapas, estaciones, platos y rechazo del paquete.

## 15. Fases y entregas

| Versión | Contenido |
|---|---|
| Previa | Prueba de las dos técnicas de cultivo (§5.1) y lámina de estilo |
| 0.1.0 | Base: ítems con icono 2D, registros, validador, estaciones, utensilios y libro con árbol. Sus 12 menús, dibujados |
| 0.2.0 | Cultivos, suelo y semillas, con sus etapas y menús dibujados |
| 0.3.0 | Nutrición, variedad y efectos, con sus menús dibujados |
| **1ª tanda: 0.4.0** | Platos servidos y estaciones en 3D definitivo, pulido, banco y cliente |
| 0.5.0 | Resto de cultivos y platos; banquetes y conservación |
| 0.6.0 | Calidad, niveles, especialización, maestría y desafíos. Mortero portátil, bolsa, delantal y guantes |
| 0.7.0 | Cocina conectada, «Preparar todo», restaurantes y concursos |
| 0.8.0 | Agricultura avanzada e integraciones |
| 0.9.0 | RPGRoll-Cooking-Industrial |
| 1.0.0 | Balance, documentación, fichas y lanzamiento |

**La 1ª tanda es mayor de lo que propuse antes** (8 cultivos, 6 estaciones y 25 platos). Con cadenas largas, seis estaciones no
llegan ni a la hogaza completa. Queda en **14 cultivos, 14 estaciones con receta, 31 platos y 52 preparaciones**, elegidos
para que todas sus cadenas se cierren. Están marcados con «1» en el catálogo.

Cada versión lleva su plan, sus pruebas y su permiso. Compilar, hacer commit, subir, publicar y desplegar se piden aparte.
Precio y fecha de venta los decide Sack. Propuesta: no vender antes de la 0.7.0.

El trabajo irá en un worktree propio, `E:\Dev\scratchpad\rpgroll-cooking`, rama `cooking`.

## 16. Lo que decide quien construya

Clases internas, tamaño de lotes y cachés, material base exacto de los ítems (si cumple §7.1), estados de bloque concretos,
distribución de ranuras, textos y cifras finas del balance dentro de las reglas de arriba.
