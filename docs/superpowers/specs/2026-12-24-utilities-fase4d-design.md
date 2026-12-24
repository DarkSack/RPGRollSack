# RPGRoll Utilities, fase 4D: quince máquinas que trabajan con ítems sueltos, bloques y entidades — diseño (2026-12-24)

Parte del diseño general `2026-11-25-rpgroll-utilities-design.md`. Lo que aquí no se dice sigue como en él, en el de la 4B
(`2026-12-03-utilities-fase4b-fluidos-design.md`) y en el de la 4C (`2026-12-12-utilities-fase4c-design.md`).

## 1. Intención

Hasta la 4C, las 22 máquinas hacen recetas: entra una clave, sale otra. La 4D añade las quince del catálogo que no caben ahí:
las que trabajan con un ítem concreto (con sus encantamientos y su desgaste) y las que tocan el mundo. Con ellas quedan 37 de
las 41 máquinas; las otras cuatro son los multibloques de la 4E, y después sale la primera venta (Base + Machines).

Son para que un jugador automatice lo que hoy hace a mano alrededor de su fábrica, sin que la fábrica pueda romper lo ajeno,
duplicar nada ni tirar los TPS.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Las quince máquinas de la sección 5, cada una como archivo de `blocks/`, con receta, modelo apagado y encendido, menú
  dibujado y textos en es, en y pt_BR.
- La experiencia como un fluido más, que se guarda, se mueve por las caras y se gasta.
- Las que tocan el mundo respetan las protecciones como la bomba: con su dueño conectado y solo donde él podría hacerlo.

**No objetivos**
- Trabajar con el dueño desconectado. Las protecciones preguntan por un jugador; la Cantera y las máquinas de área de
  RPGRoll-Machines funcionan igual.
- Meter o sacar ítems de cofres y tolvas del juego: sigue decidido que no (4A).
- Usar productos de pago como requisito: nada de peces de RPGRoll-Fishing ni encantamientos de RPGRoll-Enchantments.
- Las variantes de granja, de mobs y de mundo de las fases 8 y 9 (cosechadora, criador, aspiradores, quarries).
- Multibloques (4E), tuberías (fase 5) y Bedrock.

**Antiobjetivos** (aunque funcione, sería un fracaso)
- Que una caída del servidor duplique lo que un recolector había recogido.
- Que una máquina rompa, ponga, recoja o alimente en una zona donde su dueño no puede.
- Que el encantador baje un encantamiento, borre los datos de un ítem o dé algo que el servidor no permite.
- Que el recolector se quede con lo que otro jugador acaba de soltar o con los ítems de adorno de otro plugin.
- Un camino nuevo que saque metal de la nada. Lo que ya existe (piedra de la extrusora hasta pepitas de hierro) no se amplía.

## 3. Restricciones

- Las de la 4A a la 4C: paquete y namespace `rpgroll_utilities`, `SafeMath` y `long`, SQL solo en su hilo, ninguna tarea por
  dispositivo, `…utilities.api` solo crece, no tocar `common/`, `recipes/` ni `machines/`.
- El código va en la base; RPGRoll-Utilities-Machines trae solo archivos, recetas y arte, como hasta ahora.
- Paper 26.1.1 o posterior, solo con su API pública (sin NMS).
- Compilar, publicar, commit y push van sin preguntar (Sack, 2026-12-23). Desplegar en main y los precios, no.

## 4. Enfoques considerados

**Cómo repartir el trabajo** (elegido por Sack el 2026-12-24)

| Enfoque | Cómo es | Por qué |
|---|---|---|
| **Dos partes (elegido)** | 4D-1, las siete que trabajan por dentro; 4D-2, las ocho que tocan el mundo | Lo arriesgado (protecciones, entidades, caídas) se revisa y se prueba solo |
| Todas juntas | Un plan y un banco | Un fallo en las del mundo frena también a las otras siete |

**Cómo se construyen** (decisión mía)

| Enfoque | Cómo es | Por qué no / por qué sí |
|---|---|---|
| Todo como recetas | Ampliar `machine` con claves para «encantar», «picar»… | Una receta va de clave a clave; un ítem con desgaste o un bloque del mundo no lo son. Ensucia el motor que ya funciona |
| **Un `type` por comportamiento (elegido)** | Como `pump`: una clase por tipo y sus cifras en el YAML | El dueño del servidor ajusta cifras y listas; el motor de recetas casi no se toca |
| Acciones programables en YAML | «si hay X delante, haz Y» | Es otro producto. Más que probar y más por donde colarse |

## 5. Las quince máquinas

### 5.1 4D-1: trabajan con lo que llevan dentro

| Id | Nivel | `type` | Qué hace |
|---|---|---|---|
| `auto_crafter` | 3 | `crafter` | Repite la receta de mesa de crafteo que se le marca |
| `auto_enchanter` | 3 | `enchanter` | Pasa los encantamientos de un libro a un ítem y gasta experiencia |
| `disenchanter` | 3 | `disenchanter` | Pasa los encantamientos de un ítem a libros |
| `repairer` | 2 | `repairer` | Repara con el material del ítem y energía |
| `brewery_auto` | 3 | `machine` + `import: brewing` | Pociones de principio a fin, sin soporte |
| `auto_sorter` | 2 | `sorter` | Manda cada ítem por la cara que tiene su filtro |
| `block_generator` | 2 | `machine` | Tierra, arena, grava y arcilla con agua y energía |

**Fabricador automático.** El menú tiene una rejilla de 3×3 donde se marca la receta con ítems que no se gastan (se copia la
clave del cursor). Se guardan las claves, no pilas. El resultado sale de `Server.craftItemResult` sin jugador. Reglas:
- Solo recetas del namespace `minecraft`; `namespaces:` en su archivo admite otros. Las de otros plugins pueden depender de
  permisos o de eventos de jugador, que aquí no existen.
- Como mucho seis ingredientes distintos (sus ranuras de entrada). La entrada solo admite lo que pide el patrón, con el
  mismo filtro de siempre: ítems sin modificar.
- Lo que sobra (cubos, botellas) va a la salida. Si no cabe todo, no empieza.
- No hace las recetas de las mesas de Utilities: para eso está la ensambladora.

**Encantador.** Ranuras: el ítem, hasta cinco libros encantados, seis salidas. Usa las reglas del yunque: solo
encantamientos que el ítem admite y sin conflictos; el mismo nivel sube uno hasta el máximo; nunca baja lo que ya tiene.
- Gasta el libro, RE y experiencia: `xp-per-level` puntos por nivel resultante, el doble si es de tesoro. No aumenta el coste
  de reparación del yunque, y por eso cobra más que él.
- Solo libros con encantamientos `minecraft` y nada más. Uno con encantamientos de RPGRoll no entra.
- `enchantments.deny` en su archivo prohíbe los que se quiera; de serie, las maldiciones.
- Un libro sin nada que aportar no se gasta: la máquina se para y el menú lo dice.

**Desencantador.** Ranuras: ítems, libros, salidas. Cada operación quita un encantamiento y lo pone en un libro. El reloj del
menú elige: automático (todos, uno por libro) o uno concreto, con los mismos clics que las demás máquinas. El ítem sale cuando
no queda nada que quitar.
- No quita maldiciones ni encantamientos de RPGRoll; estos se quedan en el ítem.
- Cuesta RE y la mitad de la experiencia que ponerlo. Encantar y desencantar en vuelta siempre pierde.
- **Convive con RPGRoll-Enchantments:** ese módulo ya vende un desencantador que cobra dinero. El archivo trae
  `disable-with: [RPGRoll-Enchantments]`: con el plugin instalado la máquina no se registra, igual que con `enabled: false`.
  Quien quiera las dos borra esa línea. `disable-with` vale para cualquier bloque.

**Reparador.** Ítem gastado y su material (`ItemStack.canRepair`). Cada unidad devuelve un cuarto de la durabilidad, como en el
yunque. Cuesta RE; ni experiencia ni coste de reparación. Con `mending: false` en su archivo rechaza los que llevan
Reparación. Un ítem irrompible o sin desgaste no entra.

**Cervecería.** Es una máquina de recetas. `import: brewing` genera, desde una tabla del jar, una receta por poción: la cadena
entera en una operación, con agua del depósito, tres botellas y los ingredientes; salen tres.
- Pociones normales, largas, fuertes y arrojadizas desde cero: seis entradas bastan. La persistente parte de tres
  arrojadizas iguales y aliento de dragón, porque desde cero harían falta más ranuras.
- Tarda 400 ticks por paso, como el soporte. No pide polvo de blaze: lo sustituye la RE.
- Las claves de receta ganan la forma `POTION/<tipo>`, `SPLASH_POTION/<tipo>` y `LINGERING_POTION/<tipo>`, con el
  `PotionType` de Bukkit en minúsculas. Solo vale una poción sin otro dato que su tipo.
- Con azúcar y redstone dentro valen dos recetas, y la corta podría gastar el azúcar antes de que llegue la redstone. Por eso
  aquí el reloj elige la poción y, una vez elegida, **solo** hace esa. En automático, primero la cadena más larga.

**Clasificador.** Seis entradas, sin salidas propias. Cada cara es de entrada, de salida o cerrada, como en las demás máquinas, y
una de salida tiene hasta ocho ítems marcados; sin ninguno, es la de resto. Un ítem va a la primera cara cuyo filtro lo tenga y admita el paso; si ninguna, a una de resto; si no, espera sin
frenar a los demás. Se compara por la clave de receta y, si el ítem está modificado, por igualdad completa. Entrega a
dispositivos de Utilities pegados, con las mismas reglas de caras y de dueños que `ItemPusher`.

**Generador de bloques.** Solo YAML: recetas sin ítems, con agua, y el reloj elige. Tierra, arena, grava y arcilla. **La arena
roja no**, porque la separadora le saca pepitas de oro y sería oro de la nada. La piedra ya la hace la extrusora. Su grava y su
arena no abren nada nuevo: la trituradora ya las saca de la piedra de la extrusora, y aquí cuestan al menos lo mismo en RE.

### 5.2 4D-2: tocan el mundo

| Id | Nivel | `type` | Qué hace |
|---|---|---|---|
| `mechanical_miner` | 2 | `miner` | Rompe el bloque de delante y guarda lo que suelta |
| `block_placer` | 2 | `placer` | Pone delante el bloque que lleva |
| `mechanical_user` | 2 | `user` | Usa una herramienta o un ítem en el bloque de delante |
| `auto_fisher` | 2 | `fisher` | Pesca en el agua de delante |
| `item_collector` | 1 | `collector`, `collects: items` | Recoge los ítems sueltos de su zona |
| `xp_collector` | 2 | `collector`, `collects: experience` | Recoge los orbes de su zona a su depósito |
| `auto_feeder` | 2 | `feeder` | Da de comer a los animales de su zona |
| `industrial_detector` | 2 | `detector` | Da señal de redstone según lo que hay en su zona |

**Común a las ocho**
- **Dueño y permiso.** Con el dueño desconectado, estado `LOCKED`. Antes de cada acción se pregunta a `Protection` por él en
  el bloque afectado, con el tope de 16 negativas por tick de la bomba. Solo chunks cargados.
- **Delante.** Las cuatro primeras tienen una cara de trabajo (`data["front"]`). Al colocarla es hacia donde mira el jugador,
  arriba y abajo incluidos; un botón del menú la cambia. El display gira para que se vea.
- **Redstone.** Un botón con tres modos: siempre, con señal o sin señal. Solo en estas ocho, menos el detector.
- **Zona.** Cubo centrado en la máquina, `radius` de 1 a 16 en su archivo. Se mira cada 20 ticks, no en cada pasada.
- **Mejoras.** Velocidad y eficiencia. La de paralelo no entra en ellas.

**Minero.** Rompe con una herramienta virtual (`tool:` en su archivo, pico de hierro de serie) y lanza un `MachineBreakEvent`:
CoreProtect, oficios, menas de RPGRoll-Items y muebles lo ven como ya ven a la Cantera. Lo que suelta va a su salida; si no
cabe, no rompe. No rompe bloques con inventario, dispositivos, bloques irrompibles ni los de `deny:`.

**Colocador.** Pone bloques sin modificar en un hueco reemplazable, con las reglas del juego (`Block.canPlace`) y un
`BlockPlaceEvent` del dueño; si se cancela, no gasta nada. No pone bloques con inventario, dispositivos ni cabezas.

**Usuario mecánico.** Lista cerrada de acciones, cada una programada a mano: abonar con polvo de hueso, labrar, hacer camino,
quitar corteza, rascar y encerar cobre, y sacar panal o miel de una colmena llena. `actions:` elige cuáles. La herramienta se
gasta como en la mano y no se rompe: a un uso del final, se para. No hay jugador falso ni acciones contra entidades.

**Pescador.** Necesita `min-water` fuentes de agua (12 de serie) en el cuerpo de agua de delante, hasta cinco bloques. Saca de
una lista con pesos de su archivo (pescado, basura y tesoro), con las proporciones del juego; de serie sin libros encantados
ni nada que no se pueda escribir como material. La Pescadora de RPGRoll-Machines sigue igual.

**Recolector de objetos.** Coge pilas enteras, y solo si caben enteras. Deja en el suelo:
- las que aún no se pueden coger, las que tienen dueño y ese no es el suyo, y las que no pueden coger los mobs;
- las que lleven datos de otro plugin en la entidad (hologramas, tiendas, botín con dueño);
- las que soltó otro jugador, durante sus primeros 10 segundos.

Lleva un filtro de hasta nueve ítems, para coger solo esos o todo menos esos.

**Recolector de experiencia.** Los orbes enteros pasan a `experience` si caben. Reparación no actúa: nadie los toca.

**Alimentador.** Da a cada adulto su comida (`Animals.isBreedItem`) y lo pone en celo a nombre del dueño, y a las crías para
que crezcan. Se para cuando hay `max-animals` en su zona (24 de serie). No toca animales de RPGRoll-Ranching ni los que lleven
datos de otro plugin: tienen su propia comida y su propia cría.

**Detector.** Cuenta jugadores, monstruos, animales o ítems sueltos y compara con un número (al menos N o menos de N). Con la
condición cumplida da señal 15. Funciona como sensor: no lee nombres ni posiciones, y no cuenta a quien está en espectador o
invisible para su dueño (vanish).
- El portador normal no puede dar señal. Se prueba primero con `TARGET`, que admite fijar su potencia sin que se borre; es
  opaco, así que su display necesita brillo fijo (`Display.setBrightness`). Los proyectiles sobre él se cancelan. **Es lo
  primero que se comprueba en la 4D-2.** Si no aguanta un reinicio o una actualización vecina, el detector pasa a poner y
  quitar un bloque de redstone en su cara de trabajo, con permiso para construir ahí.

### 5.3 Experiencia líquida

- Fluido `experience`, 20 mB por punto, sin cubo ni bloque. Si falta en un `fluids.yml` instalado, vale el del jar.
- En los menús del encantador, del desencantador y del recolector, clic izquierdo en el depósito mete un nivel del jugador y clic
  derecho saca uno; con Mayús, todo. Así la 4D-1 funciona sin esperar al recolector.
- La cuenta es en puntos exactos (`calculateTotalExperiencePoints` y `setExperienceLevelAndProgress`), nunca en niveles: el
  nivel 30 vale más que el primero. Al sacar se redondea hacia abajo y el resto se queda en el depósito.

### 5.4 Caídas del servidor

El mundo lo guarda Paper y las máquinas, la base; no hay forma de escribir los dos a la vez.

**Recolectores.** Es lo grave: un ítem único recogido y guardado en la base volvería a aparecer en el suelo si el mundo no
llegó a guardarse. Solución:
1. Cada entidad recogida deja su UUID en una tabla nueva, `u_absorbed`, en la misma transacción que el contenido de la
   máquina. Es la migración 3 de la base.
2. Lo recogido se guarda en el segundo siguiente, no en el volcado de 30 s, para que apenas se pueda perder.
3. Al cargar entidades (`EntitiesLoadEvent`), la que esté en la lista se borra: ya está en una máquina.
4. En marcha se olvidan las de más de una hora, muy por encima del autoguardado. Tras un cierre limpio se vacía la lista. Tras
   una caída, las que quedaban se conservan 30 días, por los chunks que tarden en volver a cargarse.

**Minero y colocador.** Trabajan sobre un solo bloque, así que una caída puede repetir o perder, como mucho, uno por máquina.
Se acepta y se escribe en SECURITY.md.

**Meter o sacar experiencia.** El mismo riesgo ya aceptado al pasar ítems entre el jugador y un menú.

## 6. Cambios en la base

- `BlockFile`: los `type` nuevos con sus campos y sus motivos de rechazo, `disable-with` e `import: brewing`.
- `ItemPusher`: sus salidas dejan de depender de `MachineType`; cada tipo dice cuáles son.
- `RecipeItems`: claves de poción. `MachineType`: elección estricta para la cervecería.
- `DeviceDisplays`: giro por cara de trabajo y brillo fijo.
- Una interfaz de acceso al mundo para la 4D-2, ampliando la idea de `PumpWorld`, para probar sin servidor.
- El fluido `experience`, los botones de experiencia y la tabla `u_absorbed`.
- Inventario de 18 con el mismo reparto que las máquinas (entradas, salidas, mejoras y cubos), para reutilizar menús.

## 7. Arte

Modelo apagado y encendido y fondo de menú de las quince, con la skill minecraft-models y el estilo de cada nivel. En las de
la cara de trabajo, el frente se reconoce de un vistazo. Los iconos oscuros se miran sobre la casilla oscura del menú antes de
compilar (lección de la 4C-2 con el carbón y el grafito).

## 8. Pruebas

- **Unitarias, las dos partes:** cada `type` con sus campos buenos y malos; cuentas de experiencia ida y vuelta en todos los
  niveles de 0 a 100; encantar y desencantar en vuelta pierde; nunca baja un nivel; tabla de pociones completa contra
  `PotionType`; filtros del clasificador y del recolector; que ninguna receta del generador dé oro o hierro nuevos.
- **Banco 4D-1:** bots con las siete; ítem con nombre, descripción y datos que sale igual salvo lo cambiado; con y sin
  RPGRoll-Enchantments instalado; `docker kill` con ítems dentro.
- **Banco 4D-2:** GriefPrevention con dos jugadores, para cada una de las que tocan algo; dueño que se desconecta a mitad;
  diez `docker kill` con recolectores trabajando, contando ítems y experiencia antes y después; actualización desde la 4C-2
  sin perder nada colocado.
- **Rendimiento:** 100 máquinas de cada parte, y 20 recolectores con 500 ítems en el suelo. El MSPT no puede subir más de 2 ms
  sobre el mismo mundo sin ellas.
- **Cliente** al final de cada parte: modelos, giro del frente y menús.

## 9. Servidores ya instalados

Utilities no está publicado. Los archivos nuevos de `blocks/` se copian solos. La fusión de `materials.yml`, `recipes.yml` y
`blocks/` ya instalados sigue pendiente **antes de la primera venta** y no entra en la 4D.

## 10. Decisiones

**De Sack (2026-12-24):** dos partes; seguir con la 4D antes que con la venta.

**Mías, que Sack puede cambiar al aprobar:**
1. La experiencia es un fluido y se mete y se saca desde el menú.
2. Las ocho del mundo solo trabajan con su dueño conectado.
3. El desencantador se apaga solo si está RPGRoll-Enchantments. En Sackito, por tanto, no estará.
4. El encantador usa libros, no el azar de la mesa.
5. El fabricador hace solo recetas del juego.
6. El generador no da arena roja.
7. El alimentador cría hasta 24 animales por zona y no toca los de RPGRoll-Ranching.
8. El usuario mecánico tiene una lista cerrada de acciones y no actúa sobre entidades.
9. Una caída puede repetir o perder un bloque por minero o colocador.
10. Los ítems de RPGRoll-Items se pueden encantar y reparar si el juego los admite; `foreign-items: false` en el archivo de
    cada máquina lo impide.

## 11. Tamaño y orden

Dos planes, cada uno con sus pruebas, su banco, su revisión, su paso por el cliente y su cierre:

1. **4D-1.** Lo común de la base (salidas por tipo, experiencia, `disable-with`, claves de poción) y las siete de 5.1.
2. **4D-2.** Primero la prueba del detector y la tabla `u_absorbed`; después, acceso al mundo, frente, redstone y las ocho
   de 5.2.

## 12. Lo que se deja al constructor

- Ticks, RE, capacidades y recetas de fabricación, dentro de `BALANCE.md`: cada máquina cuesta como las de su nivel, y ninguna
  acción sale más barata en RE que la receta equivalente que ya existe.
- Nombres de clases, forma de los menús y orden de las tareas dentro de cada plan.
- Los textos de los motivos de parada.
