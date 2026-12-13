# RPGRoll Traders — auditoría (fase 1, 2026-12-13)

Pide: Sack. Origen: encargo «RPGRoll Traders» (comerciantes, reputación, contratos, mercados y economía
dinámica, al estilo de Goblin Traders y Bountiful con todo original).

Leído en el código de `main` (b04f0e8d). **Nada de esta auditoría se probó en un servidor.** El diseño va
aparte, cuando Sack elija enfoque.

## 1. Resumen

RPGRoll ya tiene casi todas las piezas que pide el encargo, repartidas en ocho módulos. Lo que de verdad
falta es el **comerciante en sí**: un catálogo con stock, precios por comerciante, reputación con cada uno,
aparición en el mundo y un tablero de contratos. Todo lo demás (dinero, monedas, mercado, libro de
transacciones, misiones, NPC, modelos, recetas) se puede reutilizar.

No existen los módulos **Cooking** ni **Artifacts** (ya lo anotó la auditoría de Combat). La cocina se
cubre con eventos de vanilla y con las estaciones de Crafting; los «artefactos» son los accesorios y
reliquias de Items. La identificación de artefactos no existe en ningún módulo.

## 2. Qué hay en cada módulo

| Módulo | Qué tiene que sirva | Cómo lo usaría Traders |
|---|---|---|
| **Lib** (`common`) | `VaultEconomy`; `Things` (registro `tipo:id` para dar ítems y invocar mobs de cualquier módulo); `Prices`/`PriceSource` (descuentos por jugador y facción); `SellValue`; `PaymentItems.isPlain`; `RecipeSource` (todas las recetas de todos los módulos); motor de menús YAML; `InventoryGUI`, `ChatPromptManager`, `LangManager`, `ContentManager`, `CommandWords`, `BrigadierCommands` | Base de todo. `Things` resuelve qué da y qué cobra un intercambio; `RecipeSource` alimenta el detector de arbitraje; `PriceSource` deja que la reputación de Traders abarate también `/tienda` |
| **Economy** | Varias monedas (`currencies/`), billetera con topes, `WalletBackend` para networks, **libro de transacciones** (`TransactionLedger`, por día), **mercado dinámico** (`MarketEngine`: oferta, demanda, volatilidad, recuperación, regiones y estaciones), impuestos, inflación, tienda del servidor con cupos de venta (`SellQuota`), comprador universal, subastas, empresas | Monedas propias = monedas de Economy. Cada compra y venta se apunta en su libro. Si el producto cotiza en su mercado, el precio de base sale de ahí y el volumen de los comerciantes lo mueve |
| **Crafting** | **Comercios de aldeano propios** (`villager-trades/`, aldeanos vinculados con `/craftingadmin villager bind`, costos en Economy, condiciones, calidad), estaciones, recetas | Solapa con Traders en lo más básico. Se deja como está; Traders no toca aldeanos vinculados (ver §4) |
| **NPCs** | NPC fijos con `Mannequin` (skin, pose), acciones (`MESSAGE`, `COMMAND`, `OPEN_GUI`, condicionales) y menús YAML de la Lib; dispara `NpcTalkEvent` | Un NPC de este módulo puede ser la cara de un comerciante permanente con una acción `COMMAND: rpgtraders open <id> {player}`. No expone API para crear NPC temporales |
| **Quests** | Misiones YAML con etapas, objetivos (`KILL_ENTITY`, `BREAK_BLOCK`, `COLLECT_ITEM`, `DELIVER_ITEM`, `REACH_LOCATION`, `DISCOVER_REGION`…), requisitos, recompensas, `repeatable` + `cooldown`; `ObjectiveTypeRegistry.register` y `QuestEngine.progressObjective` admiten tipos nuevos; `QuestManager.register` admite misiones creadas por código; `QuestCompleteEvent`; `NpcTalkEvent` hace avanzar `DELIVER_ITEM` con cualquier id de NPC | Los contratos se montan sobre Quests (ver §3) |
| **Pass** | Misiones diarias, semanales y de temporada sorteadas para todos, con su propio seguimiento | Segundo sistema de misiones que ya existe. Traders no lo usa, pero lo diario/semanal de Pass es el precedente de «encargos diarios» |
| **Ascension** (exige core) | **Facciones con reputación**, rivales, rangos con `price-discount` ya enchufado a `Prices` | La reputación por facción ya existe, pero exige el core. Traders no puede depender de ella (ver §3) |
| **Mobs** | Mobs YAML con modelo de FreeMinecraftModels, reskin, reglas de aparición (bioma, mundo, región, hora, altura, clima, peso), rarezas, `MobSpawnEvent`/`MobDeathEvent`, `MobEngine.spawnMob`; ya hay un `forest_goblin` hostil | Cuerpo de los comerciantes con modelo (los goblins). Falta comprobar que un mob pueda ser pasivo, invulnerable y sin despawn (`AIBehaviorDef` solo tiene metas, patrulla y región de guardia) |
| **Emotes** | Animaciones de cuerpo entero con BetterModel | Gestos de comerciantes humanos, si hace falta |
| **Seasons** | Estación actual por mundo y región, eventos de mundo (`WorldEvent`: aurora, lluvia de meteoros), API pública | Comerciantes de temporada y de evento; modificador de precios por estación |
| **Dungeons** | Mazmorras naturales e instanciadas. **Sin API pública ni eventos** | Para comerciantes dentro de mazmorras hay que añadir un gancho en Dungeons (cambio en otro módulo) |
| **Structures** | Estructuras construidas por jugadores, API pública y eventos (`StructureBuildCompleteEvent`…); almacenamiento SQL (SQLite/MySQL) con migraciones y dinero pendiente | Un «puesto comercial» puede ser un plano de Structures. Su capa SQL es el modelo para la de Traders |
| **Utilities** | Recetas de compresión (9 → 1 bloque), estaciones, SQL con migraciones, **diario** (`journal`) y **registro de auditoría** (`AuditLog`). Transmutación todavía no existe | Sus recetas entran por `RecipeSource` en el detector de arbitraje. Su diario es el modelo de la transacción segura |
| **Combat** | Eventos de golpe y maestría | Contratos de caza que pidan un arma o maestría (más adelante) |
| **Magic** (exige core) | `MagicAPI` | Hechicero: vende objetos de Magic por `Things`; nada más |
| **Items** | Ítems, rarezas, gemas, accesorios, reliquias; registra `item:` y `gema:` en `Things`; marca PDC `item-id` | Productos con rareza; reparación con su `DurabilityService` |
| **Guilds**, **Workers** | API pública; Workers tiene profesiones y horarios | Facciones de gremio y horarios: integración tardía, opcional |

## 3. Choques con el encargo

1. **Reputación por facción.** Ya existe en Ascension, pero Ascension exige el core y Traders no debe.
   Traders necesita su propia reputación con cada comerciante (eso no existe en ningún sitio). Para las
   facciones hay que elegir: guardarlas en Traders y enlazar opcionalmente con una facción de Ascension, o
   exigir Ascension para tenerlas.
2. **Contratos.** El encargo dice «no duplicar misiones». Hay dos sistemas: Quests (misiones con etapas) y
   Pass (retos diarios del pase). Quests es el que admite tipos de objetivo nuevos y misiones creadas por
   código, así que es el candidato. Riesgo: el progreso de una misión creada por código tiene que
   sobrevivir a un reinicio; con ids deterministas (mismo contrato, mismo id en cada arranque) debería,
   pero no está probado.
3. **Precios dinámicos.** Economy ya tiene un mercado de oferta y demanda por producto. Traders no debe
   montar otro: añade solo lo que es propio de un comerciante (stock, reputación, nivel, rareza) encima del
   precio que dé Economy.
4. **Comercios de aldeano de Crafting.** Hacen una parte pequeña de lo mismo (un aldeano con comercios
   propios). Juntarlos rompería un producto ya vendido; se dejan y se documenta cuál usar.
5. **Modelos en Bedrock.** FreeMinecraftModels pinta con entidades de visualización, que Geyser no muestra
   sin extensiones. Un goblin con modelo puede verse vacío en Bedrock. Hay que probarlo; la alternativa es
   un aldeano o un `Mannequin` con nombre para los jugadores de Bedrock.
6. **SQL repetido.** La capa SQL (conexión, migraciones, cola) está copiada en Structures y Utilities, no en
   la Lib. Traders sería la tercera copia, o el momento de llevarla a la Lib (lo que obliga a publicar una
   Lib nueva y a probar los dos módulos).
7. **Sackito es solo Java** desde 2026-11-16, pero el módulo se vende: la GUI tiene que funcionar con un
   solo clic izquierdo (Bedrock no tiene clic derecho ni Mayús + clic en los cofres).

## 4. Qué es nuevo de verdad

- Registro de comerciantes y de intercambios (YAML en `traders/` y `trades/`).
- Motor de intercambio con costos mixtos (ítems + dinero), compra y venta, transacción segura con diario y
  reconciliación tras un fallo o reinicio.
- Stock (global, por jugador, por comerciante), reposición, rotación, reservas y límites diarios, guardado.
- Capa de precios del comerciante (stock, reputación, nivel, rareza, evento) con límites y suavizado.
- Detector de arbitraje (ciclos de compra-venta entre comerciantes, `/tienda` y recetas).
- Reputación con cada comerciante (y quizá por facción, ver §3.1).
- Tablero de contratos, sus objetos y su recompensa en reputación.
- Aparición en el mundo: ambulantes, por bioma, subterráneos, por evento, invocados con un objeto.
- Servicios de reparación e identificación de artefactos.
- Objetos propios: tablero, puesto, campamento, monedas físicas, bolsas, sellos, licencias, cupones,
  mapas, insignias, catálogos y cofres comerciales.
- 20 comerciantes de ejemplo, con modelos originales.
