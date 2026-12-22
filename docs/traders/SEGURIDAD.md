# RPGRoll-Traders 0.8.0: repaso de seguridad

Hecho el 2026-12-22 sobre el código y con pruebas unitarias. En un servidor y con el cliente todavía no se ha comprobado: queda para el
banco de la 0.8.0.

## Lo que se encontró y se arregló

| Qué pasaba | Qué podía hacer alguien | Ahora | Prueba |
|---|---|---|---|
| Un comerciante de paso se iba y la confirmación abierta seguía vendiendo. Al irse se olvida su stock | Comprar otra vez lo que ya estaba agotado | La compra se rechaza si su ejemplar ya no está o el jugador está en otro mundo, y el menú se cierra | `OpenMenuTest`, `TraderSpawnServiceTest.itAttendsWhileItIsThere` |
| `max-uses`, `stock.per-day` y `stock.restock.amount` mal escritos (`tres`, `0.5`) se leían como 0, y 0 usos o 0 por día es «sin límite». El editor del juego hacía lo mismo con `NaN` o `0,5` usos | Una errata dejaba un intercambio sin límite, sin avisar | El archivo se rechaza y dice qué campo es | `TradeParserTest.usesThatAreNotAWholeNumberAreRejected`, `AdminMenusTest` |
| El nombre de una tienda de Economy lo escribe un jugador y pasaba entero por MiniMessage: sobre la cabeza del comerciante, en el título del menú y en el chat de su dueño | Usar otra fuente (los dibujos de los menús), saltos de línea o un nombre de 250 letras a la vista de todos | Se quedan los colores y el formato. Ni clics, ni textos flotantes, ni fuentes, ni saltos; 40 letras como mucho | `EconomyShopsTest.aShopNameKeepsItsColoursAndNothingElse` |
| Si otro plugin no dejaba aparecer un cuerpo ya puesto, o el de un puesto, se probaba cada segundo | Nada, pero cada intento es un evento para todos los plugins | Se prueba una vez por minuto en cada sitio. Ponerlo a mano o recargar no espera | `TraderSpawnServiceTest.aRefusedBodyIsTriedOnceAMinute`, `StallServiceTest` |

Un archivo con un límite mal escrito, que antes cargaba sin límite, ahora no carga: la consola dice cuál es.

## Lo que ya estaba bien y ahora tiene prueba

- Cada orden de `ADMIN`, sin su permiso: mensaje y ningún cambio; el autocompletado no enseña nada. La prueba recorre la lista del código.
- `create`, `edit`, `remove` y el editor con `../x`, `a/b`, `C:x`, vacío o 200 letras: no se crea ni se toca ningún archivo.
- `setreputation` con `NaN`, infinitos o fuera de rango, y los precios del editor con `NaN`, infinitos o negativos: rechazados. Un precio
  enorme se recorta a `max-price`.
- Con la confirmación abierta, perder el permiso o que apaguen al comerciante: la siguiente pulsación no cobra.
- Una aparición cancelada no deja fila en la base.

## Lo que se miró a mano

- **SQL:** los datos van siempre como parámetros de `PreparedStatement`. Lo que se concatena son constantes del código (columnas, tipos,
  versión del esquema) y la ruta de la copia de seguridad, con sus comillas dobladas.
- **Clics:** `GUIListener` descarta los de fuera de la ventana y cancela los del inventario propio; los menús cancelan todo y solo actúan con
  el clic izquierdo.
- **Desconexiones:** cobrar y entregar pasa en el mismo tick. A quien salió o está muerto no se le da nada en mano: va al buzón. Dos lecturas
  del buzón a la vez no lo entregan dos veces.
- **Registro:** el plugin no escribe la contraseña de la base. Si la conexión falla, el error del driver puede nombrar el servidor y el
  usuario.
- **Editor:** el permiso se mira en cada cambio, no al abrir.

## Lo que se deja así

- Un tablero de encargos abierto sigue funcionando aunque su comerciante se vaya: cobra solo por cambiar los encargos, y eso lo da.
- El menú de un puesto que se recoge sigue vendiendo hasta que se cierra: la tienda es de Economy y sigue abierta.
- Morir con el menú abierto depende de que el servidor lo cierre. Lo cierra y no cobra: visto con el cliente 26.3 (`QA-fase9.md`).
