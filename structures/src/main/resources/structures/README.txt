RPGRoll-Structures: formato de una estructura
=============================================

Cada estructura es un archivo YAML en esta carpeta (plugins/RPGRoll-Structures/structures/).
El nombre del archivo es el id (solo a-z, 0-9, _ y -): caseta.yml -> id "caseta".
El esquemático va en la carpeta hermana schematics/ (.nbt de estructura de Minecraft, o .schem de
WorldEdit/FAWE; para leer .schem hace falta WorldEdit o FastAsyncWorldEdit instalado).
Tras cambiar algo: /structuresadmin validate (revisa sin aplicar) y /structuresadmin reload.

Todas las claves (solo name, category, tier, schematic y materials son obligatorias):

  name: {es: "Caseta", en: "Hut"}   # es es obligatorio
  category: casas                   # id de categories.yml
  tier: 1                           # nivel de mesa mínimo: 1 Constructor, 2 Ingeniero, 3 Arquitecto
  schematic: caseta.nbt             # archivo dentro de schematics/
  icon: minecraft:oak_door          # opcional
  icon-model: rpgroll_structures:structure/casa_madera   # opcional: modelo de ítem del icono
  money: 0                          # opcional; con Vault se cobra entero al confirmar (sin Vault no se puede confirmar)
  permission: rpgrollstructures.build.caseta   # opcional; por defecto build.<id>
  materials:
    - {item: oak_planks, amount: 40}              # vanilla o de otro módulo (rpgroll:...)
    - {any_of: [cobblestone, stone], amount: 20}  # cualquiera de la lista
    - {item: glass_pane, amount: 4, optional: true}
  build:
    mode: progressive      # progressive (por ciclos) o instant
    order: bottom_up       # bottom_up, layers, center_out, stages o custom
    custom: [OAK_PLANKS]   # solo con order: custom
    blocks-per-cycle: 16
    ticks-per-cycle: 20
  placement:
    ground: true           # exige suelo firme
    liquids: false         # permite construir sobre líquidos
    worlds: []             # vacío = todos
    biomes: []             # vacío = todos
    replace: [GRASS_BLOCK] # bloques que la obra puede reemplazar

Un archivo con errores no entra al catálogo; el motivo sale en el log y en /structuresadmin validate.

Editor de estructuras (permiso rpgrollstructures.admin.create, solo en el juego salvo import/export/publish)
==========================================================================================================

  /structuresadmin create <id>      crea desde tu selección cúbica de WorldEdit/FAWE (opcional, solo para esto y para
                                    .schem). Rechaza lo mayor que el nivel 3 o una selección en otro mundo. Escribe
                                    schematics/<id>.nbt y structures/<id>.yml con "draft: true".
  /structuresadmin import <archivo> importa desde plugins/RPGRoll-Structures/import/: un .zip de export, o un .nbt/.schem
                                    suelto (id = nombre del archivo) que queda como borrador.
  /structuresadmin export <id>      deja exports/<id>.zip (YAML + esquemático) para pasarla a otro servidor.
  /structuresadmin publish <id>     valida con todo el catálogo; si hay problemas los lista y no publica.
  /structuresadmin edit [id]        menús de la Forja: lista, editor y materiales. Los cambios se guardan al momento y el
                                    catálogo se recarga al cerrar el menú.

Un borrador (draft: true) se carga y se valida, pero los jugadores no lo ven en el catálogo ni pueden construirlo.
Publicar quita la marca. Ojo: create, import y export corren en el hilo principal; una selección de 64x96x64 congela
el servidor ~1,5 s una vez. Para estructuras enormes sube build.blocks-per-cycle (por defecto la obra es lenta).
Un proyecto ya confirmado conserva los materiales que tenía al confirmar: cambiar el YAML no lo toca.

API pública (para otros plugins)
================================

StructuresApi 1.0.0, como servicio de Bukkit: Bukkit.getServicesManager().load(StructuresApi.class). Catálogo, obra de
una mesa, avance, requisitos que faltan a un jugador y registro de proveedores de materiales y de módulos. Eventos
(paquete api.event, todos en el hilo principal): StructureBuildStartEvent, StructureBuildProgressEvent,
StructureBuildCompleteEvent, StructureBuildCancelEvent, StructureMaterialsDepositEvent, StructurePreviewEvent y
WorkbenchUpgradeEvent. Si cancelas uno cancelable no se quita ningún ítem, no se cobra y no cambia ningún estado.

Piloto de la mesa
=================

Con SackResourcePack la mesa muestra su estado con un piloto de color (Constructor: farolillo; Ingeniero: lámpara;
Arquitecto: cristal): en reposo gris, esperando materiales ámbar, lista verde, construyendo azul (pulsa), en pausa
naranja, terminada blanco y con error rojo (pulsa). Un modelo propio en workbench.yml sin variantes usa el modelo base.
