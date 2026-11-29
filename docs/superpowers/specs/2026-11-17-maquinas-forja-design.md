# Máquinas con menús «Forja» y tres máquinas nuevas

Fecha: 2026-11-17 · Pide: Sack · Módulos: RPGRoll-Machines, RPGRoll-Enchantments, RPGRoll-Fishing, la Lib (common), el paquete de recursos de Sackito

## Para qué

Las máquinas de Sackito (Cantera, Infusor, Súper encantador) funcionan, pero sus menús son cofres
con cristales grises: no tienen personalidad. Sack quiere **menús propios, dibujados**, que se
reconozcan como «máquinas de Sackito», y quiere **más máquinas del estilo de la Cantera** que hagan
otras cosas solas: una que pesque, una que coseche y replante, una que tale. Cada una con su menú
dibujado y su modelo 3D.

Éxito: un jugador abre la Cantera, el Infusor, el Súper encantador o una máquina nueva y ve un panel de hierro remachado con su propio color y
su indicador, entiende de un vistazo qué hace la máquina y en qué estado está, y las máquinas
nuevas se ponen, se mejoran y se recogen igual que la Cantera.

## Decisiones de Sack

- Estilo **A · Forja industrial** para todos los menús: chapa de hierro, remaches, franja de
  peligro amarilla y negra, indicadores dibujados (boceto en
  `.superpowers/brainstorm/458-1794966117/content/estilo-menus.html`).
- Máquinas nuevas: **Pescadora, Granja (cosecha y replanta) y Leñadora** (tala y replanta).
- Las máquinas nuevas van **dentro de RPGRoll-Machines**, no en un módulo aparte.
- **Cambio del 2026-11-17:** al ver el arte Forja, Sack lo cambió por un estilo de colores vivos
  (referencias que pasó): cada máquina con su color, que tiñe también el inventario del jugador;
  una banda de paisaje arriba; un panel central con iconos grandes unidos por cables (mejoras,
  módulos, encendido, salida, progreso); submenús de mejoras con los niveles en fila. Arte propio,
  inspirado en esas referencias, sin copiarlas.
- Solo Java (Bedrock queda fuera desde el 2026-11-16).

## Objetivos

1. Un sistema de **fondos dibujados** para menús de cofre, reutilizable por cualquier módulo.
2. Menús Forja para la **Cantera**, el **Infusor** y el **Súper encantador**.
3. Una **base común de máquinas de área** en Machines; la Cantera pasa a ser un tipo más.
4. **Pescadora**, **Granja** y **Leñadora** sobre esa base, cada una con su menú Forja, su modelo
   3D, su receta, sus mejoras y sus textos en es/en/pt_BR.

## No objetivos

- Bedrock (ni menús ni modelos).
- Shaders del cliente.
- Cambiar lo que hacen el Infusor y el Súper encantador: solo cambia su aspecto (mi decisión).
- Más máquinas que estas tres en esta tanda (aspiradora, ordeñadora... quedan para otra vez).
- Menús Forja para el horno mejorado y el spawner: Sack nombró Cantera, Infusor y Súper
  encantador; esos dos se quedan como están en esta tanda (mi decisión).
- Un módulo nuevo ni una página de tienda nueva.

## Lo que lo haría un fracaso aunque funcione

- Que las **canteras ya puestas en producción** pierdan su sitio, sus mejoras pagadas o lo que
  tienen en el búfer.
- Que sin el paquete de recursos (otro servidor que compra Machines, o un jugador que lo rechaza)
  el menú quede ilegible: sin el pack tiene que verse como hoy, con su título de texto.
- Que las máquinas nuevas tiren los TPS: comparten el presupuesto por tick, como la Cantera.
- Que un jugador consiga cosas fuera de su claim o sin estar conectado.

## Restricciones

- **Preguntar a Sack antes de compilar** (incluidos los jar de prueba) y antes de desplegar;
  reiniciar producción solo con 0 jugadores y su OK. Sin commits ni push salvo que los pida.
- RPGRoll-Machines **se vende**: todo lo que depende del paquete de recursos de Sackito va
  apagado de fábrica en el jar (igual que hoy `item-model: ""` y `frame.enabled: false`) y se
  enciende en la configuración de producción de Sackito.
- Las texturas y modelos se generan con código (`infra/maquinas` en sackito-network, skill
  `minecraft-models`) y entran por el módulo `sackito-maquinas` de SackResourcePack.
- Pruebas en juego dentro del borde del mundo (±3000 en el overworld).
- Producción: Paper 26.1.2, GriefPrevention, CoreProtect; mundo `recursos` sin canteras.

## Enfoques considerados

**Fondos dibujados**
- *Elegido:* el fondo es un glifo de una fuente del paquete de recursos que se pone en el título
  del menú, con espacios negativos para colocarlo sobre el cofre (la técnica de ItemsAdder/Oraxen).
  SackResourcePack ya junta `font/*.json` y `InventoryGUI` ya recibe un `Component` como título.
- *Descartado:* shaders (se rompen con mods del cliente) y menús solo con ítems sin fondo (no dan
  la personalidad pedida).

**Máquinas nuevas**
- *Elegido por Sack:* una base común dentro de Machines; cada tipo aporta solo su trabajo por tick.
- *Descartado:* un módulo aparte (duplica claims, guardado y modelos, y pide licencia y tienda
  propias) y copiar la Cantera tres veces (unas 4.500 líneas casi iguales).

## Diseño

### 1. Fondos dibujados (Lib)

- Un ayudante en `common` que construye el título: espacio negativo + glifo del fondo + texto del
  título desplazado a la placa. Si el fondo no está configurado, devuelve el título de texto de
  siempre.
- Cada menú tiene en su config una clave para su fondo (por ejemplo `gui.background:
  "sackito:maquinas/cantera"`), vacía de fábrica.
- Los **indicadores que cambian** (profundidad, progreso, carga) no van en el título: son ítems
  con modelo propio en casillas, con varios niveles de llenado, para que se actualicen sin cerrar
  el menú. Los **botones** también son ítems con modelo propio dibujado.
- Sin paquete de recursos, los botones caen al material vanilla de hoy y el menú sigue usable.
- No hace falta mirar jugador por jugador si tiene el pack: en Sackito es obligatorio
  (`distribution.required: true` en SackResourcePack; quien lo rechaza no entra). Los fondos se
  encienden por configuración del servidor; de fábrica van apagados para quien compre Machines.
- El ayudante va en la Lib y sale en la misma versión que Machines y Enchantments, como cada
  versión de RPGRoll (mi decisión).

### 2. Estilo Forja

- Base común: chapa de hierro con remaches, franja de peligro arriba, casillas hundidas.
- Cada máquina lleva su **color de acento** y su **icono** en la placa del título: Cantera amarillo,
  Pescadora azul, Granja verde, Leñadora marrón, Infusor violeta y Súper encantador cian.
- Cada menú tiene su detalle propio: indicador de profundidad (Cantera), nivel de agua y
  sedal (Pescadora), parcela con brotes (Granja), tronco con anillos (Leñadora), crisol (Infusor),
  yunque con chispas (Súper encantador).
- El dibujo es pixel art a escala de Minecraft (176 px de ancho), generado por código igual que
  las texturas actuales, con vista previa PNG para que Sack lo apruebe antes de meterlo.

### 3. Base común de máquinas de área (Machines)

- Lo común a todas: posición, dueño, interruptor, estado, mejoras con niveles y de una vez,
  búfer de salida, cofre pegado, claim, máximo por jugador, mundos desactivados, holograma,
  modelo, recogerla con lo que tiene, guardado en disco y el presupuesto por tick compartido.
- Cada tipo aporta: su fichero de configuración, sus mejoras, su trabajo por tick y su menú.
- El máximo por jugador es **por tipo** (`max-per-player` en el fichero de cada máquina), así
  quien ya tiene dos canteras puede poner las nuevas (mi decisión).
- **Las canteras existentes no se tocan**: su fichero de datos se sigue leyendo tal cual; se
  pueden recoger y volver a poner con sus mejoras como hoy.
- Igual que la Cantera: solo trabaja con el dueño conectado, rompe y planta en su nombre (las
  protecciones y CoreProtect lo ven como suyo), nunca carga chunks y respeta el claim.

### 4. Las tres máquinas nuevas

**Pescadora**
- Se pone con agua delante (un mínimo de bloques de agua abiertos, como pide la pesca vanilla) y
  un cofre pegado. Cada cierto tiempo saca una captura.
- **Pesca botín vanilla y también peces de RPGRoll-Fishing** (decisión de Sack). Con
  RPGRoll-Fishing instalado, una parte de las capturas son sus especies (según el tipo de agua
  donde está), con su peso, calidad y precio; sin él, solo vanilla. Fishing tiene que ofrecer a
  las demás piezas una forma de «tirar una captura» sin jugador pescando (un servicio de la Lib,
  como `RecipeSource`), y Machines lo usa si está.
- Para que no reviente la economía de la pesca a mano (mi decisión, ajustable en su fichero):
  la proporción de peces RPGRoll por captura y la calidad máxima que puede sacar la máquina son
  configurables; de serie, una parte minoritaria de las capturas y sin la calidad más alta.
- Mejoras: velocidad, suerte del mar, cañas (varias tiradas por ciclo).
- Menú: nivel de agua detectada, sedal/progreso de la tirada, mejoras, interruptor.

**Granja**
- Mira un cuadrado centrado en ella (en su altura). Cosecha los cultivos **maduros** (trigo,
  zanahoria, patata, remolacha, verrugas, bayas...) y vuelve a plantar con una semilla de lo
  cosechado; el resto va al cofre.
- Mejoras: área, velocidad, abono (hace crecer los cultivos de su área).
- Menú: parcela con brotes según cuántos cultivos maduros ve, mejoras, interruptor.

**Leñadora**
- Mira un cuadrado centrado en ella. Tala árboles enteros (troncos conectados, con un tope por
  árbol) y planta un brote de los que suelten; lo demás al cofre.
- Mejoras: área, velocidad, hojas (rompe también las hojas para sacar brotes y manzanas).
- Menú: tronco con anillos de progreso, mejoras, interruptor.

Las tres tienen **modelo 3D propio** en estilo de las máquinas actuales, receta en la mesa de
crafteo (salen en el recetario, en el apartado «Máquinas») y su `give` en `/machines`.

### 5. Orden de trabajo

1. Fondos dibujados (Lib) + menús Forja de Cantera, Infusor y Súper encantador. Prueba en el
   cliente de Sack.
2. Base común de máquinas + Pescadora con menú y modelo. Prueba en el cliente.
3. Granja. Prueba.
4. Leñadora. Prueba.

Cada paso termina preguntando a Sack si compilar y desplegar.

## Lo que decide quien lo construya

- Formato exacto del fichero de datos de las máquinas nuevas (con la condición de seguir leyendo
  el de las canteras sin migración manual).
- Nombres de clases y de claves de configuración, y los costes y valores de las mejoras (con
  balance parecido al de la Cantera).
- Cuántos niveles de llenado tienen los indicadores.
- Qué cultivos y árboles exactos entran (todos los vanilla razonables) y el tope de troncos por
  árbol.
