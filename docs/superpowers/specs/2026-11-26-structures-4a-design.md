# RPGRoll-Structures, plan 4a: contenido de fábrica (diseño corto, 2026-11-26)

Delta sobre la spec `2026-11-23-sackstructures-design.md` (secciones 7, 8, 16 y 18). Aprobado por Sack el
2026-11-26 («Apruebo, escribe el plan»).

## Intención

Que la mesa traiga estructuras que se construyen de verdad y todos sus menús dibujados, para poder quitar
«acceso anticipado» de la tienda. Hoy (1.1.0) el catálogo sale vacío y 7 de 12 menús usan `MenuSkin.OFF`.

## Enfoques

- **Dos planes, contenido primero (elegido por Sack):** 4a = estructuras, fondos e iconos; 4b = editor de
  admin, API con eventos, Bedrock, pilotos de estado y QA final. Algo vendible antes, a cambio de dos rondas
  de compilar, publicar y desplegar.
- Un solo plan: todo sale de una vez, pero tarda mucho más en haber algo publicable.

## Qué entra

1. **Cinco estructuras** (spec §16): casa de madera (nivel 1), granja de cultivos con agua, tierra arada y
   bordes (1, módulo `farm`: funciona por mecánicas vanilla), parcela 16×16 con valla y puerta (1, módulo
   `parcel`: crea el terreno de GP o la región de WG al terminar), granja de zombis con spawner y caída a
   tolvas (2, módulo `mob_farm` con tope de mobs) y torre de piedra decorativa (2). Cada una cabe en el
   tamaño máximo de su nivel (`workbench.yml`: 16³ y 32³).
   - Se generan por código en Python, partiendo de `scratchpad/structures-20261123/hacer_nbt.py`, con su YAML,
     sus materiales (precio, spec §19) y su icono.
   - **Call de Claude:** solo `.nbt` (no también `.schem`): el lector de la Lib lee los dos y uno basta.
   - **Call de Claude:** van en el jar y se copian a `plugins/RPGRoll-Structures/{structures,schematics}` en el
     primer arranque; nunca pisan un archivo que ya exista.
2. **21 fondos**: los 7 menús sin arte (construcciones, categorías, ficha, lista, materiales, vista, obra) ×
   taller, ingenio y arcano, con `E:\Dev\sackito-network\infra\maquinas\menus_jugador.py`. Después los 12
   menús entran en `StructuresMenus.Layout.WITH_ART`.
3. **Iconos**: 8 de categoría y 5 de estructura, como modelos de ítem del pack embebido
   (`structures/src/main/resources/resourcepack/`). `categories.yml` (y el `icon:` de cada estructura) acepta
   además un id de modelo; sin pack se ve el material vanilla de respaldo.
   - **Call de Claude:** los botones van pintados en el fondo, sin icono aparte.

## Qué no entra (pasa al 4b)

Editor de admin (`create|import|export|edit`), `StructuresApi` y sus 7 eventos, `.mcpack`/Geyser, las 21
variantes de piloto por estado de la mesa y el QA final de la spec §17.

## Restricciones

- Reglas de Sack: preguntar antes de compilar jars (`gradlew test` sí); commit/push, tienda, precio, quitar
  «acceso anticipado» y producción los decide Sack.
- No tocar los cambios sin commit de otra sesión en `common/` (`Protection.java`, `ProtectionProviders.java`,
  `BlockPermissionEvent.java`, `VaultEconomy.java`, `PendingRewardMoney.java`, `ProtectionTest`).
- Pack en main: tras desplegar, `srp publish` (no `srp rebuild`).

## Cierre

Pruebas en verde, jars de desarrollo (con permiso) y banco `structures-qa` con bots y el cliente real de
Sack: construir las cinco, ver los 12 fondos en las tres familias y los iconos.

## Lo que queda al constructor

El diseño concreto de cada estructura dentro de su tamaño, las cantidades de materiales, el dibujo de cada
fondo e icono dentro de su familia y cómo se aplica el modelo al icono (componente `item_model`).
