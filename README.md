# 🛡️ RPGRoll Framework

> **RPGRoll**

Un framework RPG modular para **Minecraft Java Edition 26.1.1 (Paper)** diseñado para transformar un servidor vanilla en una experiencia de rol completa inspirada en juegos como **Dungeons & Dragons**, MMORPGs clásicos y sistemas RPG modernos.

Ya no es un único plugin: es un **ecosistema de 1 core + 24 addons independientes** sobre una librería común (`RPGRoll-Lib`), cada uno instalable por separado — incluye un asset pipeline de resource packs (`SackResourcePack`) que no depende de ningún otro módulo.

📖 **Documentación completa:** [docs.sackito.online](https://docs.sackito.online/)

☕ **¿Te gusta el proyecto?** Puedes apoyarlo con una donación en [Ko-fi](https://ko-fi.com/sackito).

---

# 🆕 Novedades recientes

## Nuevo módulo: RPGRoll-Utilities-Transport 1.0.0 (acceso anticipado), con RPGRoll-Utilities 1.1.0

Necesita RPGRoll-Utilities 1.1.0 y RPGRoll-Lib 1.1.16 o posterior. Funciona sin el core y sin mods en el cliente.

- 📦 **Tuberías de objetos** — entre máquinas, cofres, barriles y shulkers, con filtros, prioridades, reparto y redstone
- 💧 **Conductos** — de fluidos, de experiencia y uno universal que lo lleva todo, con válvulas
- 📡 **Enlaces y señales** — puentes entre redes, transmisores inalámbricos, conector entre dimensiones y cable de redstone
- 🔎 **Indexador** — un menú con lo que hay en todos los cofres de la red, con buscador, para sacarlo de ahí
- 🎨 **Modelos 3D y menús dibujados** — tras instalarlo, `/srp publish`

## RPGRoll-Lib 1.1.19 y RPGRoll-Furniture 1.1.15

- 🧩 **Lib** — `ItemContainers`: un plugin con cajones o almacenes propios los ofrece a los demás. Las tuberías y el indexador de RPGRoll-Utilities ya la usan — ejemplo en [`docs/utilities/ARCHITECTURE.md`](docs/utilities/ARCHITECTURE.md)
- 🗄️ **Furniture** — sus muebles que guardan se ofrecen por ahí. Sigue valiendo la Lib 1.1.16

## Nuevos módulos: RPGRoll-Utilities 1.0.0 y RPGRoll-Utilities-Machines 1.0.0 (acceso anticipado)

Necesitan RPGRoll-Lib 1.1.16 o posterior; Machines necesita además RPGRoll-Utilities. Funcionan sin el core y sin mods en el cliente.

- ⚡ **Energía, fluidos y materiales** — cinco generadores, cables y baterías de cinco niveles, tanques, bomba, cuatro mesas, 47 materiales y bloques comprimidos
- 🏭 **41 máquinas** — minerales, fluidos, circuitos, automatización y ocho que trabajan en el mundo; cuatro son de varios bloques
- 🎨 **Modelos 3D y menús dibujados** — van en el paquete de SackResourcePack: tras instalarlos, `/srp publish`
- 🧩 **Un archivo YAML por bloque** — copia uno y tienes otro. Al actualizar, tus cambios se respetan

## Nuevo módulo: RPGRoll-Combat 1.0.0

Necesita RPGRoll-Lib 1.1.16 o posterior. Funciona sin el core y sin mods en el cliente.

- ⚔️ **25 familias de armas** — cada una con su combo, ataque pesado que se carga, ataque en carrera, de salto y en caída, y una técnica en la tecla F. Valen también las armas de Minecraft y las de RPGRoll-Items
- 🛡️ **Defensa activa** — guardia, parry, contraataque y esquiva con doble toque, todo con stamina (la de RPGRoll-Extras, o una propia)
- 🌟 **Maestrías** — cada familia sube de nivel al usarla y tiene su árbol
- 🎨 **34 armas con modelo propio y siete menús dibujados** — van en el paquete de SackResourcePack: tras instalarlo, `/srp publish`. Se hacen en la mesa de crafteo y en la de herrería

## RPGRoll-Items 1.1.17

- 🐛 **Actualiza si tienes armas que hacen daño extra al golpear** — una habilidad o acción `ENTITY_HIT` con `DAMAGE` se disparaba a sí misma sin fin y tiraba el servidor al primer golpe. Pasaba también en versiones anteriores, con RPGRoll-Combat o sin él. Lo mismo podía pasar con `EXPLOSION` y con dos armaduras o escudos que devuelven daño. Ahora ese daño cuenta una vez: ni vuelve a disparar la habilidad ni suma otra vez el bono del arma

## RPGRoll-Items 1.1.15

- ⚔️ **Dos stats que ya hacen algo** — con RPGRoll-Combat, `attack_speed` acorta o alarga los ataques y `armor_penetration` ignora parte de la armadura, las dos en %. La penetración también ignora la `defense` de otros ítems, con Combat o sin él

## Sin Vault ya no falla nada: Core 1.1.12, Items 1.1.16, Machines 1.1.16, Quests 1.1.14, Ranching 1.1.14 y Workers 1.1.14

Los seis necesitan RPGRoll-Lib 1.1.16 o posterior. Sale también **RPGRoll-Lib 1.1.18**.

- 🐛 **Servidores sin Vault** — un precio, una mejora con coste, un salario, el dinero de un trabajo o `GIVE_MONEY` cortaban la acción con un error en la consola. Ahora las mejoras de Items y los salarios de Workers son gratis, las de Machines con precio no se pueden pagar, y los trabajos y las misiones dan el resto de sus premios
- 🐛 **Core** — si la base de datos falla al guardar un personaje, se reintenta cada 30 segundos y no se pierde al salir el jugador. La experiencia de los niveles que no están en `levelup-rewards.yml` se calcula entre los que sí: **los intermedios piden más que antes**
- 🐛 **Ranching** — comprar o vender un animal comprueba que la oferta sigue igual y devuelve el dinero si algo falla
- 🐛 **Workers** — un trabajador que cobra por entrega solo deja los objetos en el almacén si se le puede pagar
- 🐛 **Lib** — un menú con fondo y sin título ya se abre a quien no tiene el paquete de recursos

## RPGRoll-Extras 1.1.14

- 🎨 **Menús dibujados** — el menú del servidor, los warps, las cerraduras, las mochilas y el panel de necesidades traen su fondo y sus botones en el jar. Tus menús de `menus/` también: cada uno elige con `background:`
- 🔧 **Al actualizar** pon `menus.pack: auto` en `config.yml`, reinicia y ejecuta `/srp publish`
- 🐛 `/warps` y las listas del panel tienen páginas, y un YAML con un error ya no se guarda vacío — lista completa en [`docs/extras/CHANGELOG.md`](docs/extras/CHANGELOG.md)

## RPGRoll-Furniture 1.1.14

Necesita RPGRoll-Lib 1.1.16 o posterior: con una más vieja se desactiva y la consola dice qué falta.

- 🎨 **Menús dibujados** — el catálogo, el carpintero, los muebles que guardan y las papeleras traen su fondo y sus botones en el jar. En un almacén abierto por varios, cada uno lo ve según tenga o no el paquete
- 🔧 **Al actualizar** pon `menus.pack: auto` en `config.yml`, reinicia y ejecuta `/srp publish`
- 🐛 El catálogo ya funciona sin Vault, no se pierden muebles con el inventario lleno y Mayús+clic en el carpintero no se queja al acabarse el material — lista completa en [`docs/furniture/CHANGELOG.md`](docs/furniture/CHANGELOG.md)

## SackResourcePack 1.1.12

- 🔧 **Paquete servido desde Caddy o nginx** — la 1.1.11 creaba `build/resourcepack.zip` legible solo para el usuario del servidor, y un servidor web aparte respondía 403. Si usas el servidor HTTP del plugin no te afectaba

## RPGRoll-Crates 1.1.14

Necesita RPGRoll-Lib 1.1.16 o posterior: con una más vieja se desactiva y la consola dice qué falta.

- 🎪 **Menús dibujados** — la ruleta, los cofres de tesoro y los 2 menús de `/crate browser` llevan fondo propio si usas SackResourcePack: tras actualizar, `menus.pack: auto` y `/srp publish`. Quien no tenga el paquete ve los de cofre
- 🔧 **Tesoros y ruleta** — apagar el servidor con un cofre de tesoro abierto ya no borra su botín ni deja abrirlo otra vez, y un icono no válido ya no gasta la llave sin dar premio
- 📝 **Arreglos del editor** — las listas largas tienen páginas, los hologramas cambian al momento, un valor mal escrito avisa en vez de guardarse y guardar ya no borra `translations`

## RPGRoll-Enchantments 1.2.0

Necesita RPGRoll-Lib 1.1.16 o posterior: con una más vieja se desactiva y la consola dice qué falta.

- ⬆️ **Más nivel** — el Súper encantador llega a cinco niveles por encima del máximo vanilla (Afilado X) y admite topes propios hasta XX con `caps`. Lifesteal y Filo avanzado llegan a X
- ✨ **55 encantamientos nuevos, 72 en total** — sangrado, ejecución, cadena de rayos, flecha buscadora, andanada, último aliento, telequinesis, vínculo... todos en `enchantments/*.yml`
- 🧩 **Mucho más en el YAML** — fórmulas (`2 + {level} * 1.5`), varias habilidades por encantamiento, recargas, retrasos y repeticiones, efectos en área, condiciones con `&&`, `||` e `in`, 14 triggers y 32 efectos nuevos. Todo explicado en `_reference_full.yml`; lo mal escrito se avisa en consola
- 🔧 **Yunque** — ya no recorta los niveles por encima del máximo, un libro de nivel bajo no rebaja el ítem, y dos libros o dos ítems iguales se combinan
- 📖 **Menús dibujados** — los 2 menús de `/renchant browser` llevan fondo propio si usas SackResourcePack: tras actualizar, `/srp publish`. Quien no tenga el paquete ve los de cofre

## SackResourcePack 1.1.11

- 🏭 **Menús dibujados** — los 2 menús de `/srp gui` llevan fondo propio. Quien no tenga el paquete ve los de cofre
- 🔧 **Reconstruir ya no rompe la descarga** — tras `/srp rebuild`, a quien entraba le fallaba el paquete hasta publicar. Y un paquete con el mismo contenido ya no se vuelve a descargar
- 🔍 **Explorador de Assets** — se abre sin congelar el servidor aunque haya decenas de miles de archivos, y las definiciones de ítem se ven con su propio modelo

## RPGRoll-FX 1.1.10

Necesita RPGRoll-Lib 1.1.16 o posterior: con una más vieja se desactiva y la consola dice qué falta.

- 🎆 **Menús dibujados** — los 2 menús de `/rpgfx browser` llevan fondo propio si usas SackResourcePack: tras actualizar, `/srp publish`. Quien no tenga el paquete ve los de cofre
- 🔧 **Arreglos del editor** — guardar ya no borra `translations` ni crea otro archivo con el mismo id, un valor puede llevar comas (`color=#FFD27A,#FF5A1F`), una partícula, un sonido o una poción que no existen avisan en vez de guardarse, y la lista de efectos y los pasos tienen páginas

## RPGRoll-Chat 1.1.12

Necesita RPGRoll-Lib 1.1.16 o posterior: con una más vieja se desactiva y la consola dice qué falta.

- 💬 **Menús dibujados** — los 8 menús de `/chatadmin browser` llevan fondo propio si usas SackResourcePack: tras actualizar, `/srp publish`. Quien no tenga el paquete ve los de cofre
- 🔧 **Arreglos del editor** — guardar ya no borra `translations` ni crea otro archivo con el mismo id, el menú vuelve solo tras escribir en el chat, el clic derecho vacía los campos opcionales, un valor mal escrito avisa en vez de guardarse y las listas largas tienen páginas
- 🌍 **Comandos en tu idioma** — `/canal unirse`, `/ignorar`, `/idioma aprender`… en español y portugués; los nombres en inglés siguen funcionando

## RPGRoll-Mobs 1.11.0 y RPGRoll-Dungeons 1.4.3

- 👑 **Seis jefes de altar nuevos** — Mímico ancestral (junglas), Serpiente abisal (costas), Guardián celestial (cerezos), Gólem cristalino (cuevas de espeleotemas), Bestia corrupta (bosque carmesí) y Dragón elemental (tierras baldías). Ya son catorce
- 🐉 **Jefes que vuelan** — despegan, atacan desde el aire y bajan en picado. Si les haces bastante daño arriba, caen aturdidos. Con espada también se les gana: pasan más tiempo abajo que arriba
- 🧩 **Jefes por partes** — a la Serpiente se le pega en cualquier tramo; al Gólem hay que romperle los cristales para quitarle la coraza
- 🎯 **Ataques nuevos** — uno en el que hay que correr al refugio, uno que se hunde y sale bajo ti, uno que te traga hasta que tus compañeros lo golpeen y cadenas de varios golpes. Todo en YAML, para los tuyos también
- 🏰 **Dificultad** — en los altares sube también el daño de los ataques del jefe; en Dungeons, un jefe ya no se queda en 1024 de vida: lo que falte se descuenta del daño que recibe
- 🔧 **Arreglo** — un crítico de RPGRoll contra una criatura con modelo quitaba el doble o más, en lugar de la mitad más

## RPGRoll-Mobs 1.10.1

- 🏹 **Flechas contra criaturas con modelo** — con FreeMinecraftModels, su daño llegaba sin decir quién había disparado: los jefes de altar no lo recibían y las demás criaturas no sabían de quién venía. Ahora cuentan como cualquier flecha, también para el reparto del botín, y la armadura de la criatura las frena

## RPGRoll-Mobs 1.10.0 y RPGRoll-Dungeons 1.4.2

Mobs necesita RPGRoll-Lib 1.1.16 o posterior. Los archivos de `ai/`, `elites/`, `variants/` y `mobs/bosses/` que no hayas editado se actualizan solos al arrancar. Los que editaste no se tocan: su versión nueva queda en `.rpgroll/actualizaciones/`, dentro de la carpeta de Mobs.

- 👑 **Jefes con estilo propio** — cada uno se mueve a su manera: gira, guarda distancia, pega y se aparta o no para de avanzar. Tienen la misma vida y el mismo daño
- 🎯 **Apuntan, recuerdan y castigan** — con `lead` un ataque se adelanta a quien se mueve, repiten menos lo que esquivas y no esperan si te curas. Todo sigue avisando antes de caer
- 🧠 **Más formas de pelear** — once perfiles nuevos en `ai/`; las variantes y las élites eligen el suyo con `ai-profile`, y slimes, blazes, ghasts y fantasmas pueden esquivar flechas
- 🏰 **Dungeons** — las criaturas de una sala saben dónde está tu grupo y vuelven si se salen; las de una ruina la defienden
- 🔧 **Arreglos** — uno de cada veinte jefes con base de zombi nacía como cría, y a veces montado en un pollo, sin poder moverse. Y una criatura lejos de los jugadores podía desaparecer y dejar la oleada sin terminar

## RPGRoll-Mobs 1.9.1

- 🔧 **Vida de los jefes** — los jefes y las demás criaturas de `mobs/` con base de zombi ya no nacen a veces con más vida de la que dice su archivo (heredaban la del zombi líder de Minecraft), ni llaman a otros zombis al golpearlas

## RPGRoll-Mobs 1.9.0 y RPGRoll-Magic 1.1.14

Mobs necesita RPGRoll-Lib 1.1.16 o posterior. Magic es opcional para Mobs: sin él, o con uno más viejo, los ataques con hechizo no salen y la pelea sigue.

- 👑 **Cinco jefes de altar nuevos** — Reina arácnida, Titán glaciar, Caballero espectral, Coloso de piedra y Devorador del vacío, cada uno con modelo, fases y botín propios. Se ven en `/altares`. Si usas SackResourcePack, `/srp publish` tras actualizar
- ✨ **Criaturas que lanzan hechizos** — la acción `CAST_SPELL` lanza cualquier hechizo de Magic desde el YAML de una criatura, hacia la marca del suelo. Solo alcanza a jugadores, no rompe bloques y se corta si la criatura muere
- 🔮 **Magic 1.1.14** — escuela del vacío y tres hechizos: Lanza de Hielo, Onda Espectral y Grieta del Vacío. No están en ningún grimorio: ningún jugador los recibe al actualizar
- 🔧 **Arreglo** — las criaturas camufladas ya no llenan la consola de avisos al descargarse su chunk

## RPGRoll-Seasons 1.1.10

Necesita RPGRoll-Lib 1.1.16 o posterior: con una más vieja se desactiva y la consola dice qué falta.

- 🍂 **Menús dibujados** — los 12 menús de `/seasonsadmin browser` llevan fondo propio si usas SackResourcePack: tras actualizar, `/srp publish`. Quien no tenga el paquete ve los de cofre
- 🔧 **Arreglos del editor** — guardar ya no borra `translations` ni crea otro archivo con el mismo id, el menú vuelve solo tras escribir en el chat, «Volver» lleva al menú anterior y un valor mal escrito avisa en vez de borrar los que había

## RPGRoll-Ascension 1.1.10

Necesita RPGRoll-Lib 1.1.16 o posterior: con una más vieja se desactiva y la consola dice qué falta.

- 🌟 **Menús dibujados** — los 20 menús de `/ascendadmin browser` llevan fondo propio si usas SackResourcePack: tras actualizar, `/srp publish`. Quien no tenga el paquete ve los de cofre
- 🔧 **Arreglos del editor** — guardar ya no borra `translations` ni crea otro archivo con el mismo id, el menú vuelve solo tras escribir en el chat, el clic derecho vacía los campos y un valor mal escrito ya no borra los que había

## Nuevo módulo: RPGRoll-Traders 1.0.2

Necesita RPGRoll-Lib 1.1.16 o posterior. El dinero lo ponen RPGRoll-Economy o Vault; sin ellos solo hay trueques.

- 🛒 **Veinte comerciantes** — goblins en las cuevas, el granjero de día, el contrabandista de noche, un mercader del vacío… Compran, venden y cambian con stock, ofertas y precios que se mueven
- 🤝 **Reputación y encargos** — cada comerciante recuerda a cada jugador, y cuatro tableros reparten encargos diarios, semanales y especiales
- 🏪 **Puestos de jugador** — un tendero vende lo de tu tienda de RPGRoll-Economy
- 🎨 **Skins, modelos y menús propios** — van en el paquete de SackResourcePack: tras instalarlo, `/srp publish`. Quien rechace el paquete ve las skins en morado y negro, así que conviene hacerlo obligatorio

## RPGRoll-Machines 1.1.15

Necesita RPGRoll-Lib 1.1.16 o posterior, igual que la 1.1.14.

- 🏭 **Módulos de la cantera** — al recogerla y volver a ponerla, cada módulo (toque de seda, autofundido y filtro) sigue encendido o apagado como lo dejaste; antes salían todos encendidos, y el toque de seda anula la fortuna. Las que ya tengas recogidas saldrán encendidas una última vez

## RPGRoll-Effects 1.1.10 y RPGRoll-Lib 1.1.17

Effects necesita RPGRoll-Lib 1.1.16 o posterior: con una más vieja se desactiva y la consola dice qué falta.

- ⚗️ **Effects 1.1.10, menús dibujados** — los 5 menús de `/rpgeffects browser` llevan fondo propio si usas SackResourcePack: tras actualizar, `/srp publish`. Quien no tenga el paquete ve los de cofre
- 🔧 **Effects 1.1.10, arreglos del editor** — guardar ya no borra `translations` ni crea otro archivo con el mismo id, «Volver» regresa al editor, el menú vuelve solo tras escribir en el chat y el clic derecho vacía «Se transforma en», etiquetas y conflictos
- 🧰 **RPGRoll-Lib 1.1.17** — un menú que se abría otra vez estando ya abierto dejaba de responder y permitía sacar sus iconos. Pasaba en la Veterinaria de Ranching y en la lista de Effects, los dos de administradores. No cambia nada más respecto a la 1.1.16

## RPGRoll-NPCs 1.1.11

Necesita RPGRoll-Lib 1.1.16: con una más vieja se desactiva y la consola dice qué falta.

- 🧵 **Menús dibujados** — los 5 menús de `/npc` llevan fondo propio si usas SackResourcePack: tras actualizar, `/srp publish`. Quien no tenga el paquete ve los de cofre
- 🔧 **Arreglos del editor** — guardar un menú ya no borra su fondo, relleno, modelos, permisos ni traducciones, no se crean archivos repetidos con el mismo id, y el menú se cierra para escribir en el chat y vuelve solo

## RPGRoll-Quests 1.1.13

- 📜 **Menús dibujados** — los 4 menús de `/questadmin browser` llevan fondo propio si usas SackResourcePack: tras actualizar, `/srp publish`. Quien no tenga el paquete ve los de cofre
- 🔧 **Arreglos del editor** — el menú vuelve solo tras escribir en el chat, y guardar ya no borra `translations` ni crea otro archivo con el mismo id

## RPGRoll-Lib 1.1.16 y ocho módulos

Todos necesitan RPGRoll-Lib 1.1.16: con una más vieja se desactivan y la consola dice qué falta.

- 🧰 **RPGRoll-Lib 1.1.16** — antes de poner un mueble, crear un warp o usar una estación pregunta a todos los que protegen zonas: GriefPrevention, WorldGuard y Towny por su API; territorios de gremio, mazmorras, obras y otros plugins, por sus eventos. La pregunta ya no cuenta como una rotura de verdad
- 🏰 **Dungeons 1.4.1 y Structures 1.3.7** — quien no tiene el paquete de recursos ve los menús de cofre de siempre, en vez de cuadros morados
- 🔐 **Extras 1.1.13** — cerraduras con código para cofres, barriles, puertas, trampillas y puertas de valla: llave en blanco, teclado de 4 dígitos y copias de la llave. Se apagan con `locks.enabled: false`
- 💰 **Pass 1.1.12 y Quests 1.1.12** — si la economía falla al pagar una recompensa, el dinero queda pendiente y se reintenta cada minuto mientras el jugador está conectado
- 📿 **Items 1.1.14** — clic derecho con un amuleto abre `/amuletos`, cinco amuletos estrenan textura (los ya entregados se actualizan solos) y la mesa de crafteo ya no da error con casillas vacías
- 🌍 **Extras, Guilds, Items, Machines, Pass y Quests** — los comandos aceptan su nombre en español, inglés y portugués (`/gremio crear`, `/mision empezar`, `/objeto mejorar`); los de siempre siguen valiendo

## RPGRoll-Traps 1.2.1 y RPGRoll-Structures 1.3.2

- 🪤 **RPGRoll-Traps 1.2.0** — trampas de jugadores: se craftean (o se dan con `/trapadmin give`), se colocan como un bloque y quedan a nombre de quien las puso; ni él ni su equipo o gremio las disparan. Con Mayús + clic derecho y un bloque en la mano se camuflan. Ocho trampas nuevas con modelo propio (cepo, respiradero de llamas, runa de escarcha, alarma de cuerda, bobina Tesla y pinchos de hierro, oro y diamante para granjas de mobs) y el frasco alquímico, la munición de la torreta alquimista. Solo necesita RPGRoll-Lib 1.1.14
- 🏗️ **RPGRoll-Structures 1.3.1** — reparar cobra solo los ítems de los bloques que faltan. La 1.3.0 sacó el plugin del acceso anticipado: 5 estructuras de fábrica, luz piloto de 7 colores en la mesa, editor dentro del juego (`/structuresadmin create`, `import`, `export`, `publish`, `edit`) y API con 7 eventos
- 🔧 **Traps 1.2.1 y Structures 1.3.2** — arreglos: la munición ya no se lanza ni enciende fuego con la mano, el frasco alquímico ya no dice «Sin efectos», el aviso de camuflaje dice el nombre del bloque, la ayuda de `/trapadmin` lista `give` y reparar ya no escribe un aviso falso en la consola.
- En los dos, las descripciones largas de los ítems y de los menús se parten en varias líneas

## RPGRoll-Structures 1.1.0 (acceso anticipado) y Lib 1.1.14

- 🏗️ **RPGRoll-Structures 1.1.0** — la mesa ya construye. Catálogo por categorías, ficha con materiales y tiempo, vista previa en el mundo que se mueve y se gira, depósito de materiales y obra que se levanta sola por tandas (y sigue tras un reinicio). Las estructuras salen de tus esquemáticos `.nbt` o `.schem` (WorldEdit/FAWE) con un YAML cada una. Reparar cobra solo lo que falta; `upgrade_from` mejora una construcción a otra más grande sin tirarla (cofres y bloques puestos a mano se quedan). Respeta WorldGuard y GriefPrevention, cobra dinero con Vault y trae módulos de granja, granja de mobs (vanilla o MythicMobs) y parcela con terreno propio. **Acceso anticipado:** aún no trae estructuras de fábrica
- 🧰 **RPGRoll-Lib 1.1.14** — paquete `structure`: lectores de `.nbt` y `.schem` y giros de esquemáticos (WorldEdit/FAWE opcional)

## RPGRoll-Structures 1.0.1 (acceso anticipado) y Lib 1.1.13

- 🏗️ **RPGRoll-Structures** — la mesa de construcción de tres niveles (Constructor, Ingeniero y Arquitecto): se fabrica, se coloca, se mejora en el sitio pagando materiales (y dinero con Vault), se comparte con jugadores de confianza y no la rompen explosiones, pistones ni el Wither. Cada nivel trae su modelo (banco de carpintero, banco de pizarra y redstone, pedestal de runas), que SackResourcePack reparte solo. Menús de Centro, Mejoras (cada requisito con ✔ o ✘), Confirmar, Acceso y Ayuda, con fondo dibujado por nivel si `menus.pack` apunta a tu paquete. **Acceso anticipado:** el catálogo de estructuras, los materiales y la obra salen como «Próximamente» y llegan en próximas versiones
- 🧰 **RPGRoll-Lib 1.1.13** — `/dar` crea un ítem por unidad en vez de clonar el primero. Structures la necesita (usa `Things` para dar la mesa por nombre de nivel)

## Versión 1.1.11

- 🗺️ **Tesoros enterrados (Crates)** — `treasures/` y `/tesoro give <jugador> <id>`: un mapa que lleva a un punto del bioma elegido, una X de partículas, un cofre con modelo propio, guardianes y su botín. Respeta las protecciones
- 🏴‍☠️ **Packs Mareas Malditas (15-35) y Dinastía de Jade (40-60)** — en `packs/`: raza, clases, rango de oficio, armas y armaduras con modelo 3D, magia, mobs y jefes, historia de 5 misiones, NPCs, mazmorra, trampas, estación, tienda, caja, muebles y dos tesoros enterrados por pack
- 🎁 **Dar a otro jugador desde la consola** — `magicadmin givecatalyst|givegrimoire <id> [jugador]` y `fishingadmin giverod|givebait <id> [jugador]`; `ranchingadmin spawn` desde la consola saca el animal junto a su dueño. Así misiones, menús, cajas y rangos pueden darlos
- ⌨️ **Autocompletado en todos los comandos** — `/w`, `/react` y `/chatlog` (Chat) ya sugieren; además ítems y niveles en `/craftingadmin give`, `/renchant apply|give`, `/itemadmin give`, `/rpg job setlevel` y `/rpg restore`, carpinteros en `/muebles fabricar`, categorías y opciones en `/quest`, coordenadas y rotación en `/dungeonadmin structure paste`, y jugador y cantidad en `/trapadmin turret|ammo give`
- 🏭 **Máquinas de área (Machines)** — Pescadora, Granja y Leñadora trabajan solas dentro de tu claim; la Pescadora saca peces de RPGRoll-Fishing
- 🖼️ **Más menús con fondo dibujado** — subastas, banco y empresas (Economy), gremios (Guilds) y warps (Extras)

Necesitan **RPGRoll-Lib 1.1.11**: Lib, core, Crates, Magic, Fishing, Ranching, Chat, Crafting, Furniture, Quests, Pass, Traps, Dungeons, Enchantments, Items, Extras, Machines y Emotes. Guilds y Economy van en 1.1.10.

## Versión 1.1.9

- 🖼️ **Menús con fondo dibujado** — RPGRoll-Lib trae `MenuBackground`/`MenuSkin`: con `menus.pack` (vacío de fábrica) los menús de raza, clase, trabajos y confirmación (core), `/tienda` y tiendas de jugadores (Economy), pase, misiones y recompensa diaria (Pass) y el recetario (Recipes) usan el fondo y los botones de tu paquete de recursos. Sin él, se ven los menús de cofre de siempre
- ✨ **Súper encantador por lista (Enchantments)** — una fila por encantamiento, vanilla y del plugin, con una barra de niveles; nada se cobra hasta pulsar Encantar. Coste por rareza (`rarity-levels`, `rarity-lapis`) y tope por encima del máximo vanilla. Nuevo **Infusor**: graba el efecto de una poción en una pieza de armadura
- 🌡️ **Menú de admin de necesidades (Extras)** — `/extrasadmin menu`: encender o apagar cada necesidad, velocidad (`needs-speed`), temperatura apagable, mundos sin necesidades, pausa por AFK y control de cada jugador (barras, curar efectos, Curar todo, Inmune)
- 📦 **Ordenar cofres e inventario (Extras)** — Shift + clic en una casilla vacía, `/ordenar` (`on`/`off` por jugador) y la **Varita de orden** (palo + cofre). Solo contenedores de bloque y el cofre de ender: nunca menús de plugins. Además, **elevadores** fabricables y el **Reforzador** (bloques irrompibles)
- 👹 **Rarezas, barra de vida y bestiario (Mobs)** — común, raro, legendario y galáctico con más vida, daño, botín, XP y dinero; barra de vida al golpear (Java y Bedrock); `/bestiario` (`/bestiary`, `/pokedex`) con las bajas por rareza
- 💰 **Tope diario de venta (Economy)** — `daily-limits`: precio entero, luego reducido y después nada hasta el día siguiente, para que canteras y granjas no fabriquen dinero sin fin
- 🏭 **Machines** — mejoras de cantera en 4 filas y menú de módulos; marco 3D en spawners mejorados (`frame` en `spawners.yml`)
- 📖 **Recipes** — catálogo por tipos, con apartados para lo del servidor y lo de tus plugins; las recetas que publica un plugin con sus ingredientes reales ganan a las que solo ve Bukkit
- 📜 **Quests** `/quest continuar` · 🛡️ **Guilds** placeholders `team_rank`, `guild_rank` y `guild_balance` · 💬 **Chat** avisa si nadie te oyó en un canal de cercanía · 🪑 **Furniture** `crafting.enabled` · 🌊 **Disasters** ya no carga chunks descargados (podía colgar el servidor) · 📋 **TAB** el sidebar se repinta solo · ⚔️ **core** `combat.incoming_damage_multiplier` y resumen de raza y clase antes de crear el personaje

## Anteriores

Cambios aplicados en todo el ecosistema:

- 🚀 **Migración completa a Paper 26.1.1 (Java 25)** — se abandona el soporte a 1.21.1: los 21 módulos (core + 20 addons) ahora compilan contra la nueva API de Paper. Incluye la renombrada de todas las constantes de `Attribute` (se les quitó el prefijo `GENERIC_`/`PLAYER_`/`ZOMBIE_`) y la adaptación a que `Sound` dejó de ser un `Enum` plano
- 🖱️ **Botones "Volver" arreglados en todas las GUIs** — encantamientos, tiendas de NPCs, chat, crates y RPGRoll-FX: el botón `Volver`/`Cerrar` reabría el menú anterior sin cerrar de verdad el inventario activo, dejando la GUI "congelada". Corregido en 59 archivos (el `reopen()` de cada GUI ahora usa `open()` en vez de `build()`)
- 🧟 **Mobs de RPGRoll-Mobs vuelven a moverse y patrullar** — se removía la IA nativa de Bukkit (`Mob#setAware(false)`) para evitar que interfiriera con el motor de IA propio, pero esa misma llamada también bloquea el sistema de pathfinding de Paper, dejando a los mobs completamente estáticos. Ya no se desactiva
- ✏️ **`/renchant remove` corregido** — ahora resuelve el encantamiento por su id real antes de intentar removerlo, en vez de fallar silenciosamente
- ⌨️ **Autocompletado (Tab) real en todos los plugins** — cada comando (`/rpg`, `/rpgeffects`, `/mobadmin`, `/renchant`, etc.) sugiere ahora desde el contenido real registrado: razas, clases, encantamientos, efectos, tipos de entidad, ítems, jugadores online, mundos, etc. — no solo la lista de subcomandos
- 🎨 **Colores de texto 100% configurables desde YAML** — todos los módulos soportan ahora los 4 formatos de color en cualquier mensaje configurable: códigos clásicos (`&b&l`), hex por carácter (`&#RRGGBB`), hex estilo BungeeCord (`&x&R&R&G&G&B&B`) y MiniMessage completo, incluyendo gradientes (`<gradient:#54daf4:#545eb6>texto</gradient>`). Antes el color venía parcialmente fijo en el código Java
- 🔎 **Buscador global en la documentación** — la web de docs ahora tiene una barra de búsqueda (Ctrl/Cmd+K) que indexa cada página y cada sección de cada addon
- 📚 **Ejemplo de referencia "todos los campos" en cada addon** — cada uno de los addons con contenido YAML incluye un archivo `_reference_full.yml` (o equivalente) que documenta absolutamente todas las opciones disponibles para su tipo de contenido principal, espejado en la web de documentación. El guion bajo hace que **no se cargue**: es documentación, no contenido de juego (quítaselo a una copia para probarlo)
- 💰 **Nuevo addon: RPGRoll-Economy** — monedas múltiples, wallets, bancos y préstamos, mercado dinámico con oferta/demanda real, tiendas de jugador, subastas, empresas, impuestos y libro mayor de transacciones. También se registra como proveedor del servicio Economy de Vault, dejando funcional al resto del ecosistema (Jobs, Guilds, Items, Workers) sin tocar esos módulos
- ⚒️ **Nuevo addon: RPGRoll-Crafting** — recetas personalizadas con ingredientes/condiciones ricas y sistema de calidad, estaciones de crafteo propias (multi-etapa, con combustible), puente con las estaciones vanilla que exponen una API de receta genérica (mesa de crafteo, familia de hornos, cortadora de piedra, mesa de herrería) y motores dedicados de yunque y fermentación
- 🎭 **Reskin visual de mobs y animales** — RPGRoll-Mobs y RPGRoll-Ranching pueden ahora mostrar un modelo completamente custom (no solo el mob/animal vanilla) sin depender de ModelEngine/BetterModel: la entidad real queda invisible y se le monta una entidad `ItemDisplay` como pasajero, portando un ítem con `CustomModelData` propio. Ranching usa un reskin único por raza; **RPGRoll-Mobs va más allá y soporta una lista de skins por mob** (`model.skins`), sorteada por peso al spawnear y persistida (nunca vuelve a sortear en la vida del mob). Las texturas se sincronizan solas hacia SackResourcePack (si está instalado) desde una carpeta `resourcepack/` en cada plugin — mismo mecanismo que ya usa RPGRoll-Items
- 🎣 **RPGRoll-Fishing ahora sincroniza sus texturas solo** — las especies ya soportaban `custom-model-data`, pero faltaba conectar esa carpeta `resourcepack/` con SackResourcePack; ahora se sincroniza sola al arrancar el plugin, igual que Items/Mobs/Ranching
- 👷 **RPGRoll-Workers ahora también soporta reskin visual por profesión** — mismo mecanismo (`ItemDisplay` pasajero) que Ranching: un minero, granjero, etc. puede mostrar un modelo completamente custom en vez del `entity-type` vanilla. De paso se corrigió un leak preexistente: el worker nunca se limpiaba de memoria/disco al morir su entidad
- 🌍 **RPGRoll-Economy: economías regionales + integración activa con Guilds/Seasons** — `MarketEngine.price(producto, ubicación)` aplica ahora un multiplicador por `MarketRegion` (caja AABB con precios distintos por zona, ej. "el mineral es más barato en esta ciudad minera") y otro por estación activa (`season-modifiers` del producto, ej. las cosechas bajan de precio en `harvest`) si RPGRoll-Seasons está instalado. Además, una tarea periódica cobra un impuesto `PROPERTY` a cada guild por cada `GuildTerritory` que tenga reclamada (descontado de su `GuildVault` real vía `GuildsAPI`) — antes Guilds/Seasons solo eran dependencias de compilación, sin ningún código en runtime usándolas
- 📀 **Empaquetado/distribución final** — `./gradlew release` arma un único `.zip` versionado con todos los plugins incluidos en settings.gradle.kts, fallando la build si algún módulo quedó en una versión distinta al resto. Core y NPCs (los únicos dos que shadean dependencias propias) resuelven solos su jar final vía `shadowJar`, el resto vía `jar` — ver la sección "Distribución" más abajo
- 🧰 **Nueva herramienta web: Diseñador de TAB** — RPGRoll-TAB es el único addon sin GUI Studio dentro del juego, así que en su lugar la web de documentación suma un tool 100% en el navegador (como el Diseñador de Salas de Dungeons) que arma con formularios los 10 tipos de contenido de TAB — perfiles, contextos, scoreboards, tablists, nametags, belowname, bossbars, sorting, teams y animaciones — y genera el YAML exacto que lee cada `*Parser.java`, listo para copiar o descargar

---

# ✨ Características

## Núcleo (`RPGRoll` / core)

- 🎭 Clases y 🧬 Razas (con bonificaciones, efectos pasivos y habilidades únicas)
- ⚒️ Trabajos (Jobs)
- ⭐ Niveles y 📈 Experiencia (XP)
- ❤️ Estadísticas y atributos del jugador (asignables)
- 💎 Traits y ⚔️ Skills (habilidades activas usables)
- 🖼️ Editores visuales (GUI) para razas, clases, trabajos, skills y traits
- 🧩 API pública (módulo `api`) para que otros plugins integren contra RPGRoll

## Ecosistema de addons

Cada addon extiende el core con un sistema completo propio, construido por **componentes/YAML configurables** (no hardcodeado en Java) y con su propio editor visual (GUI "Studio"):

| Addon                   | Qué agrega                                                                                                |
| ----------------------- | --------------------------------------------------------------------------------------------------------- |
| 🧑‍🤝‍🧑 **NPCs**             | NPCs interactuables (tiendas, diálogos, menús) como Mannequins nativos, sin ProtocolLib                   |
| 🎁 **Crates**           | Cajas con ruleta de premios, integrables con DecentHolograms                                              |
| ✨ **Enchantments**     | Encantamientos personalizados basados en componentes (triggers/condiciones/efectos), súper encantador por lista e Infusor |
| 📜 **Quests**           | Misiones ramificadas por etapas, objetivos, condiciones y eventos                                         |
| 🎒 **Items**            | Ítems personalizados con stats, sockets, skins, mejoras y recetas                                         |
| 🌟 **Ascension**        | Progresión avanzada: evolución de razas, especialización de clases, talentos, prestigio, legado y afinidades; logros con criterios y recompensas, facciones con reputación, rangos y rivalidades, títulos, rangos de oficio que desbloquean recetas, y razas, clases, rasgos y especializaciones secretas |
| 👹 **Mobs**             | Mobs, jefes e invocaciones a medida (componentes, fases, IA propia, loot, reskin visual propio), rarezas de mobs vanilla, barra de vida y bestiario |
| 🏰 **Dungeons**         | Mazmorras instanciadas: salas, oleadas, jefes, dificultades, ranking; estructuras NATIVE/CUSTOM y schematics de WorldEdit (opcional) |
| 🛡️ **Guilds**           | Equipos temporales (Teams) y organizaciones permanentes (Guilds)                                          |
| 💬 **Chat**             | Canales, proximidad, idiomas, roles, whisper, antispam, reacciones, logs                                  |
| 🎆 **RPGRoll-FX**      | Librería reusable de partículas con formas, sonidos, títulos/actionbar/bossbar                            |
| 🌀 **RPGRoll-Effects**  | Motor de efectos de estado (buffs/debuffs/auras) aplicable desde cualquier addon                          |
| 🪄 **RPGRoll-Magic**    | Escuelas de magia, hechizos por componentes, maná, catalizadores, grimorios, runas                        |
| 🍂 **RPGRoll-Seasons**  | Calendario y estaciones: clima, temperatura por bioma, vegetación dinámica, eventos mundiales             |
| 🎣 **RPGRoll-Fishing**  | Pesca como profesión: especies, cañas/carnadas, minijuego, tesoros, enciclopedia de capturas              |
| 🐄 **RPGRoll-Ranching** | Ganadería viva: genética hereditaria, reproducción, nutrición, bienestar, enfermedades/vacunas, reskin visual por raza |
| 👷 **RPGRoll-Workers**  | NPCs trabajadores autónomos con IA por reglas, necesidades, logística, economía y reskin visual propio    |
| 📦 **SackResourcePack** | Asset pipeline standalone: fusión de resource packs, CustomModelData, build+hash, distribución automática |
| 💰 **RPGRoll-Economy**  | Monedas múltiples, wallets, bancos/préstamos, mercado dinámico con oferta/demanda, tiendas, subastas, empresas, impuestos y libro mayor — proveedor del servicio Economy de Vault |
| ⚒️ **RPGRoll-Crafting** | Recetas personalizadas (ingredientes/condiciones ricas, calidad), estaciones de crafteo propias, puente con estaciones vanilla y motores de yunque/fermentación |
| 📋 **RPGRoll-TAB**      | TabList, Scoreboard, Nametags, BelowName y BossBars 100% personalizables por placeholders — perfiles, contextos y animaciones por YAML (o el Diseñador de TAB en la web) |
| 🌡️ **RPGRoll-Extras**  | Necesidades y condiciones de supervivencia configurables (sed, stamina, fatiga, temperatura, oxígeno, estrés) con umbrales que aplican efectos, menú de admin, ordenar cofres e inventario, elevadores y Reforzador |
| 🪤 **RPGRoll-Traps**    | Motor de trampas/mecanismos por YAML: triggers/condiciones/acciones/cadenas, bloques reforzados con llave, puertas secretas, torretas autónomas con munición y cámaras; y trampas de jugador que se craftean, se camuflan y defienden su base |
| 📖 **RPGRoll-Recipes**  | Recetario al estilo JEI: cómo se hace y para qué sirve cada objeto, leyendo las recetas vanilla, las de cualquier plugin, la fermentación y las estaciones de RPGRoll (`RecipeSource` en RPGRoll-Lib para que cualquier plugin publique las suyas) |
| 🏗️ **RPGRoll-Structures** | Mesa de construcción de tres niveles que levanta estructuras desde tus esquemáticos (.nbt/.schem) con materiales, vista previa, reparación, mejoras, protección de zona y módulos de granja y parcela. Trae 5 estructuras de fábrica, editor dentro del juego y API |
| 🏭 **RPGRoll-Machines** | Máquinas: hornos, altos hornos y ahumadores mejorables (velocidad, combustible, doble resultado), spawners con mejoras, pila y recogida con toque de seda, y canteras que excavan solas dentro del claim de su dueño (fortuna, toque de seda, autofundido, filtro) |
| ⚔️ **RPGRoll-Combat** | Combate RPG sin mods: 25 familias de armas con combos, ataques cargados, técnicas, guardia, parry, esquiva, stamina y maestrías con árbol. Trae 34 armas con modelo propio y todo se ajusta en YAML |
| ⚡ **RPGRoll-Utilities** | Energía y tecnología sin mods: generadores, cables, baterías, tanques, bomba, cuatro mesas, 47 materiales y bloques comprimidos, con recetario y protección por dueño. Es la base de Utilities-Machines |
| ⚙️ **RPGRoll-Utilities-Machines** | 41 máquinas para RPGRoll-Utilities, cuatro de varios bloques, con mejoras, caras y recetas en YAML. Necesita RPGRoll-Utilities |
| 📦 **RPGRoll-Utilities-Transport** | Tuberías, conductos, enlaces inalámbricos y entre dimensiones, cable de señales e indexador de cofres para RPGRoll-Utilities. Necesita RPGRoll-Utilities 1.1.0 |
| 🛒 **RPGRoll-Traders** | Comerciantes con cara propia: tienda con stock y precios que se mueven, aparición por bioma, hora, estructura o evento, reputación y facciones, encargos, puestos de jugador, editor dentro del juego y detector de dinero infinito. Trae 20 comerciantes de fábrica |

Ver el detalle completo de cada uno (comandos, permisos, formato YAML, ejemplos) en el sitio de documentación (`UI/`).

---

# 🧩 Ecosistema de módulos

| Módulo           | Comando raíz                                     | Depende de (hard)       | Integraciones opcionales                                                | Precio estimado |
| ---------------- | ------------------------------------------------ | ----------------------- | ----------------------------------------------------------------------- | --------------- |
| `core` (RPGRoll) | `/rpg`                                           | RPGRoll-Lib             | Vault, PlaceholderAPI                                                   | **$20**         |
| NPCs             | `/npc`                                           | RPGRoll-Lib **1.1.16**  | Quests, SackResourcePack                                                | **$8**          |
| Crates           | `/crate`                                         | RPGRoll-Lib **1.1.16**  | DecentHolograms, SackResourcePack                                       | **$6**          |
| Enchantments     | `/renchant`                                      | RPGRoll-Lib **1.1.16**  | SackResourcePack, PlaceholderAPI, Vault                                 | **$10**         |
| Quests           | `/quest`, `/questadmin`                          | RPGRoll-Lib **1.1.16**  | PlaceholderAPI, SackResourcePack                                        | **$12**         |
| Items            | `/item`, `/itemadmin`                            | RPGRoll-Lib **1.1.16**  | Enchantments, Vault, PlaceholderAPI                                     | **$15**         |
| Ascension        | `/ascend`, `/ascendadmin`                        | RPGRoll-Lib **1.1.16**, **RPGRoll** | Enchantments, Quests, PlaceholderAPI, SackResourcePack                  | **$16**         |
| Mobs             | `/mobadmin`                                      | RPGRoll-Lib             | Items, Quests, PlaceholderAPI, SackResourcePack                         | **$15**         |
| Dungeons         | `/dungeon`, `/dungeonadmin`                      | RPGRoll-Lib **1.1.16**, Mobs, Guilds | Items, Quests, PlaceholderAPI, WorldEdit                                | **$15**         |
| Guilds           | `/guild`, `/team`, `/guildadmin`                 | RPGRoll-Lib **1.1.16**  | Items, Quests, Vault, PlaceholderAPI                                    | **$12**         |
| Chat             | `/channel`, `/w`, `/language`, `/chatadmin`, ... | RPGRoll-Lib **1.1.16**  | Guilds, PlaceholderAPI, SackResourcePack                                | **$10**         |
| RPGRoll-FX       | `/rpgfx`                                         | RPGRoll-Lib **1.1.16**  | SackResourcePack                                                        | **$6**          |
| RPGRoll-Effects  | `/rpgeffects`                                    | RPGRoll-Lib **1.1.16**  | RPGRoll-FX, Guilds, SackResourcePack                                   | **$10**         |
| RPGRoll-Magic    | `/magic`, `/magicadmin`                          | RPGRoll-Lib, **RPGRoll** | RPGRoll-FX, RPGRoll-Effects                                            | **$18**         |
| RPGRoll-Seasons  | `/seasons`, `/seasonsadmin`                      | RPGRoll-Lib **1.1.16**  | RPGRoll-FX, RPGRoll-Effects, Mobs, SackResourcePack                    | **$14**         |
| RPGRoll-Fishing  | `/fishing`, `/fishingadmin`                      | RPGRoll-Lib             | RPGRoll-FX, RPGRoll-Effects, Seasons, SackResourcePack                 | **$14**         |
| RPGRoll-Ranching | `/ranching`, `/ranchingadmin`                    | RPGRoll-Lib **1.1.16**  | RPGRoll-FX, RPGRoll-Effects, Seasons, SackResourcePack                 | **$16**         |
| RPGRoll-Workers  | `/workers`, `/workersadmin`                      | RPGRoll-Lib **1.1.16**  | RPGRoll-FX, RPGRoll-Effects, Seasons, Ranching, Fishing, Guilds, Vault, SackResourcePack | **$16**         |
| SackResourcePack | `/srp`                                           | _(ninguno, standalone)_ | S3 (subida remota)                                                      | **$12**         |
| RPGRoll-Economy  | `/economy`, `/economyadmin`                      | RPGRoll-Lib             | Vault, PlaceholderAPI, Guilds, Seasons                                  | **$18**         |
| RPGRoll-Crafting | `/crafting`, `/craftingadmin`                    | RPGRoll-Lib             | Items, Economy, Guilds, Seasons                                         | **$17**         |
| RPGRoll-TAB      | `/tabadmin`                                      | RPGRoll-Lib             | ProtocolLib, PlaceholderAPI                                             | **$19**         |
| RPGRoll-Extras   | `/extrasadmin`                                   | RPGRoll-Lib **1.1.16**  | SackResourcePack, RPGRoll-TAB, RPGRoll-Seasons, PlaceholderAPI, Vault                     | **$13**         |
| RPGRoll-Traps    | `/trapadmin`                                     | RPGRoll-Lib **1.1.14**  | Guilds, Items, RPGRoll-Effects, Mobs, PlaceholderAPI                    | **$14**         |
| RPGRoll-Pass     | `/pase`, `/diario`, `/votar`, `/passadmin`       | RPGRoll-Lib **1.1.16**  | Quests, Mobs, Crates, Items, Votifier, Vault                            | **$12**         |
| RPGRoll-Furniture | `/muebles`, `/furnitureadmin`                  | RPGRoll-Lib **1.1.16**  | SackResourcePack, Vault                                                 | **$14**         |
| RPGRoll-Emotes   | `/emotes`, `/emote`, `/emotesadmin`              | RPGRoll-Lib, **BetterModel** | SackResourcePack, RPGRoll-Magic                                    | —               |
| RPGRoll-Recipes  | `/recetas` (`/jei`)                              | RPGRoll-Lib             | Crafting, Furniture, Items, Extras (solo orden de carga)                | **$8**          |
| RPGRoll-Machines | `/machines`                                      | RPGRoll-Lib **1.1.16**  | Vault, GriefPrevention, Items, Crates                                   | **$14**         |
| RPGRoll-Structures | `/structures`, `/structuresadmin`              | RPGRoll-Lib **1.1.16**  | SackResourcePack, Vault, WorldEdit/FAWE, WorldGuard, GriefPrevention, MythicMobs | **$12**         |
| RPGRoll-Combat   | `/rpgcombat` (`/combate`)                        | RPGRoll-Lib **1.1.16**  | SackResourcePack, Items, Extras, Effects, Guilds, Magic, PlaceholderAPI | $14.99          |
| RPGRoll-Utilities | `/rpgu` (`/utilidades`)                         | RPGRoll-Lib **1.1.16**  | SackResourcePack, Recipes, GriefPrevention, WorldGuard                  | $14.99          |
| RPGRoll-Utilities-Machines | —                                       | RPGRoll-Lib **1.1.16**, RPGRoll-Utilities | SackResourcePack                                      | $4.99           |
| RPGRoll-Utilities-Transport | —                                      | RPGRoll-Lib **1.1.16**, RPGRoll-Utilities **1.1.0** | SackResourcePack, Furniture                           | $4.99           |
| RPGRoll-Traders  | `/rpgtraders`                                    | RPGRoll-Lib **1.1.16**  | SackResourcePack, Economy, Vault, Items, NPCs, Mobs, Ascension, Quests, Crafting, Seasons, Dungeons, Structures, FreeMinecraftModels, PlaceholderAPI, ItemsAdder, Oraxen, Nexo | $9.99     |

**Solo Ascension y Magic necesitan el core**: prestigio y hechizos trabajan directamente sobre el
personaje (nivel, maná, vida, stats de combate). El resto funciona **con o sin** `RPGRoll`: si el core
está instalado, leen nivel, raza, clase, oficios y maná del personaje (requisitos, recompensas de EXP,
HUD de equipo...) a través de `RPGRoll-Lib`; si no, esos requisitos no aplican y las recompensas de EXP
de personaje se omiten, pero el módulo funciona completo. La economía se toma directamente de Vault.

Todos los comandos administrativos, de jugador y con contenido dinámico (razas, ítems, encantamientos, especies, entidades, etc.) tienen **autocompletado real por Tab**.

Los precios son estimados (USD) en función de la complejidad de cada módulo — el canal de venta es [voxel.shop](https://voxel.shop).

---

# 📦 Compatibilidad

| Software        | Versión                        |
| --------------- | ------------------------------ |
| Minecraft       | **26.1.1**                     |
| Paper           | ✅                             |
| Java            | **25**                         |
| Vault           | Opcional (Soft Depend)         |
| PlaceholderAPI  | Opcional (Soft Depend)         |
| ProtocolLib     | Opcional (Soft Depend, TAB)    |
| DecentHolograms | Opcional (Soft Depend, Crates) |

---

# 📀 Distribución (para quien mantiene el repo)

Cada módulo lleva su versión en su `build.gradle.kts` y su `plugin.yml` (hoy de `1.1.9` a `1.1.11`: solo suben los que cambian). Para armar
el paquete de release completo del ecosistema (exige el mismo número en todos los módulos):

```bash
./gradlew release
```

Esto arma `build/distributions/RPGRoll-Ecosystem-<versión>.zip` con el `.jar` final de todos los plugins
incluidos en `settings.gradle.kts` que tienen `src/main/resources/plugin.yml` (30 actualmente,
incluidos RPGRoll-Lib, core, Machines y Recipes), más un `MANIFEST.txt` con la lista. WorldForge es
un build independiente. Antes de copiar los jars, `checkReleaseVersions` falla
la build si algún módulo quedó en una versión distinta al resto — evita publicar un release con addons
desincronizados. Los dos módulos que empaquetan dependencias propias (`core` shadea `:api` y el licenciamiento; `npcs`
shadea y reubica OkHttp) usan su `shadowJar`, no el jar plano — la tarea ya lo resuelve sola por módulo, no
hace falta tocar nada al agregar un addon nuevo mientras siga la convención `rpgroll.addon-conventions`.

Al terminar, `verifyRelease` compara el SHA-256 de cada jar del zip con el jar compilado de su módulo y falla
si falta alguno, si sobra alguno o si alguno no coincide. Esa tarea se ejecuta **siempre**, también cuando el
resto sale `UP-TO-DATE`: los archivos que arma Gradle son reproducibles, así que recompilar sin cambiar nada
da jars idénticos byte a byte y el zip conserva su fecha original. Eso es correcto, pero desde fuera se parece
demasiado a "el zip se quedó viejo", y antes de publicar esa duda hay que poder resolverla sin mirar fechas.
El `MANIFEST.txt` del zip lleva esos mismos SHA-256, para comprobar más tarde que el jar instalado en un
servidor es el que salió del release.

No corre como parte de `./gradlew build` — es completamente opt-in.

El release también ejecuta `checkModels` (Python 3.8+, sin dependencias). Valida límites de cajas
Java, referencias de modelos/texturas, huesos de Blockbench y recursos de attachables Bedrock.
Se puede lanzar por separado con `./gradlew checkModels` o incluir la configuración de la network:

```bash
python tools/validate-models.py --network ../sackito-network --out informe-modelos.json
```

Es una comprobación estática. La armadura puesta, las animaciones y el resultado de los loaders
siguen necesitando revisión dentro de los clientes Java y Bedrock.

---

# 🔧 Instalación

> ⚠️ Los módulos de RPGRoll son de **pago** — se compran en la tienda oficial, [shop.sackito.online](https://shop.sackito.online), que es también desde donde se descargan los `.jar`.

**Licencia.** Al comprar te llega una clave `RPGR-` por correo, y queda guardada en [Mis compras](https://shop.sackito.online/mis-compras). Cada plugin crea al arrancar `plugins/<plugin>/license.yml`; pega la clave en el campo `key` y reinicia:

```yaml
key: 'RPGR-XXXXX-XXXXX-XXXXX-XXXXX'
```

No hay nada más que configurar: el plugin sabe solo a qué servicio consultar. Si la conseguiste apoyando en Ko-fi o Patreon, es el mismo tipo de clave — crea tu cuenta en la tienda con el mismo correo y aparecerá en *Mis compras* con sus descargas.

Si el servicio de licencias no responde, el plugin **no** te bloquea: se apoya en la última validación correcta durante 7 días.

1. Descarga los `.jar` de los módulos que quieras usar.
2. Coloca **siempre `RPGRoll-Lib`** dentro de `plugins/`: es la librería compartida del ecosistema, gratuita y sin licencia, y la necesitan todos los módulos (excepto `SackResourcePack`, que es standalone). Añade también `RPGRoll` (core) si usas Ascension o Magic, o si quieres personajes (nivel, raza, clase, oficios) que el resto de módulos pueda aprovechar.
3. Agrega los addons que quieras encima, respetando sus dependencias duras (ver tabla de [Ecosistema de módulos](#-ecosistema-de-módulos)) — por ejemplo, `Dungeons` requiere que `Mobs` y `Guilds` ya estén instalados.
4. Reinicia el servidor.

```
plugins/
├── RPGRoll-Lib.jar
├── RPGRoll.jar          (opcional salvo Ascension/Magic)
├── RPGRoll-Items.jar
├── RPGRoll-Enchantments.jar
├── RPGRoll-Mobs.jar
├── RPGRoll-Guilds.jar
├── RPGRoll-Dungeons.jar
└── ...
```

> ⚠️ **No cambies `online-mode` una vez que el servidor tenga personajes creados.** RPGRoll guarda a cada jugador por **UUID** en `players.db` (y en el resto de bases de datos de los addons). Minecraft asigna un UUID distinto al mismo nombre de usuario según el servidor esté en modo online u offline, así que alternar `online-mode` hace que RPGRoll trate esa cuenta como un personaje totalmente nuevo — el original queda huérfano en la base de datos, no se fusiona ni se migra automáticamente. Elige un modo antes de lanzar el servidor en serio y no lo cambies después.

---

# 🎮 Comandos

Comando principal del core:

```
/rpg
```

Alias:

```
/rpgroll
/dnd
```

Cada addon agrega su propio comando raíz (ver tabla de [Ecosistema de módulos](#-ecosistema-de-módulos)) — por ejemplo `/npc`, `/quest`, `/mobadmin`, `/magic`, `/srp`.

## 👤 Comandos de Jugador (core)

| Comando         | Descripción                  | Permiso                   |
| --------------- | ---------------------------- | ------------------------- |
| `/rpg create`   | Crear personaje              | `rpgroll.player.create`   |
| `/rpg stats`    | Ver estadísticas             | `rpgroll.player.stats`    |
| `/rpg mystats`  | Ver estadísticas detalladas  | `rpgroll.player.mystats`  |
| `/rpg level`    | Ver nivel y experiencia      | `rpgroll.player.level`    |
| `/rpg class`    | Ver o cambiar clase          | `rpgroll.player.class`    |
| `/rpg race`     | Ver o cambiar raza           | `rpgroll.player.race`     |
| `/rpg jobs`     | Ver y gestionar trabajos     | `rpgroll.player.jobs`     |
| `/rpg skills`   | Ver habilidades              | `rpgroll.player.skills`   |
| `/rpg traits`   | Ver traits                   | `rpgroll.player.traits`   |
| `/rpg allocate` | Gastar puntos de estadística | `rpgroll.player.allocate` |
| `/rpg useskill` | Usar una habilidad aprendida | `rpgroll.player.useskill` |

## 👑 Comandos de Administrador (core)

| Comando                           | Descripción                        | Permiso                    |
| --------------------------------- | ---------------------------------- | -------------------------- |
| `/rpg reload`                     | Recargar configuración             | `rpgroll.admin.reload`     |
| `/rpg addxp <jugador> <cantidad>` | Agregar experiencia                | `rpgroll.admin.addxp`      |
| `/rpg levelup <jugador>`          | Subir nivel (Debug)                | `rpgroll.admin.levelup`    |
| `/rpg gui`                        | Abrir interfaces en modo preview   | `rpgroll.admin.gui`        |
| `/rpg setrace <jugador> <raza>`   | Cambiar la raza de un jugador      | `rpgroll.admin.setrace`    |
| `/rpg setclass <jugador> <clase>` | Cambiar la clase de un jugador     | `rpgroll.admin.setclass`   |
| `/rpg resetstats <jugador>`       | Reiniciar y reembolsar atributos   | `rpgroll.admin.resetstats` |
| `/rpg job <sub> <jugador>`        | Gestionar trabajos de jugadores    | `rpgroll.admin.job`        |
| `/rpg content`                    | Editor visual de razas/clases/etc. | `rpgroll.admin.content`    |

---

# 🔐 Permisos

Cada módulo define su propio árbol de permisos con el mismo patrón `rpgroll<addon>.<player|admin>.*` (por ejemplo `rpgrollnpcs.admin.*`, `rpgrollmobs.admin.*`, `rpgrollmagic.use`). El del core es:

## Jugador

```
rpgroll.player.*
```

Incluye: `create`, `stats`, `mystats`, `level`, `class`, `race`, `jobs`, `skills`, `traits`, `allocate`, `useskill`.

## Administrador

```
rpgroll.admin.*
```

Incluye: `reload`, `addxp`, `levelup`, `gui`, `setrace`, `setclass`, `resetstats`, `job`, `content`.

## Acceso total

```
rpgroll.*
```

---

# 🎨 Personalización de textos

Todos los mensajes configurables desde YAML aceptan cualquiera de estos 4 formatos de color, elegidos libremente por quien edita el archivo (nunca fijos en el código Java):

- Legacy clásico: `&b&lArquero`
- Hex por carácter: `&#54DAF4B&#54C8EB...`
- Hex estilo BungeeCord: `&x&5&4&D&A&F&4...`
- MiniMessage, incluyendo gradientes: `<gradient:#54daf4:#545eb6>Arquero</gradient>`

---

# 🧩 Integraciones

Actualmente soporta (todas opcionales salvo donde se indica):

- **Vault** — RPGRoll-Economy se registra como proveedor del servicio Economy; Items/Guilds/Workers lo consumen para pagos y salarios
- **PlaceholderAPI** — placeholders en casi todos los addons
- **ProtocolLib** — opcional, lo usa RPGRoll-TAB
- **DecentHolograms** — hologramas en Crates
- **S3 (SigV4)** — subida remota de resource packs en SackResourcePack

---

# 🛠️ Tecnologías

- Java 25
- Gradle (multi-módulo, con `build-logic` como plugin de convenciones y Shadow)
- Paper API 26.1.1
- Adventure API (`Component`, MiniMessage, `LegacyComponentSerializer`)
- SQLite
- Vault API
- React + TypeScript (sitio de documentación en `UI/`)

---

# 📖 Filosofía del proyecto

RPGRoll no busca ser simplemente un plugin con niveles.

El objetivo es convertirse en un **Framework RPG** que permita a cualquier servidor construir su propio mundo de fantasía mediante sistemas modulares, altamente configurables y fáciles de extender — cada addon es su propio motor basado en componentes/YAML, no una lista fija de opciones.

La idea es que prácticamente cualquier mecánica RPG pueda implementarse utilizando este framework.

---

# ❤️ Estado del desarrollo

El core, RPGRoll-Lib y los 24 addons descritos arriba están implementados, compilando y en la versión **1.0.0**.

---

# ☕ Apoya el proyecto

Puedes comprar los módulos en [shop.sackito.online](https://shop.sackito.online), o si quieres apoyar el desarrollo, puedes donar en [Ko-fi](https://ko-fi.com/sackito). Cualquier aporte ayuda a que el proyecto siga avanzando.

---

# 📄 Licencia

Software propietario — todos los derechos reservados. **El código es visible, pero no es libre.**

Este repositorio es público para que se pueda leer y auditar el trabajo, no para reutilizarlo. El uso está sujeto a los términos de la [Licencia de Uso Comercial (EULA)](LICENSE): puedes instalar y ejecutar en tus propios servidores los módulos que hayas comprado, pero no redistribuirlos, revenderlos, ni publicar builds derivadas.

Que el código esté a la vista no lo convierte en código abierto: no hay permiso de uso, copia ni modificación más allá de lo que dice el EULA.

---

## 👨‍💻 Autor

**Sack**

Framework RPG para servidores Paper inspirado en Dungeons & Dragons y MMORPGs.
