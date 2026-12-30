# RPGRoll Utilities — Estado del desarrollo

Última actualización: 2026-12-30.

## Fase actual: 6C · Pedidos — probada en el banco y vista en el cliente

Plan `docs/superpowers/plans/2026-12-29-utilities-fase6c-pedidos.md` (spec `2026-12-29-utilities-fase6c-pedidos-design.md`, aprobada por Sack).
A la venta desde el 2026-12-30 con la base 1.3.0; en producción desde ese día, probada allí con el cliente. Detalle en `QA.md`, «Fase 6C» y «Jars de venta 1.3.0».

| Criterio | Estado |
|---|---|
| 64 procesadores avanzados desde mineral, con un clic y sin plantillas | Hecho: banco `criterio`, 20 pasos, exacto |
| Un corte en cualquier momento no pierde ni duplica | Hecho: 32 cortes, 32 exactos |
| Cancelar devuelve lo no gastado y lo ya hecho | Hecho: banco `cancelar`, en seis momentos |
| Las máquinas dan turno y vuelven a lo suyo | Hecho: banco `mina` |
| Una máquina rota solo cuesta su parte, y se vuelve a pedir | Hecho: banco `romper` |
| Quien no tiene permiso no puede pedir | Hecho: banco `personas` |
| Actualizar no cambia nada | Hecho: desde los mundos de la 5D y la 6B |
| Tiempos de los pedidos y del cálculo | Hecho: dentro de los topes |
| Modelos y menús dibujados | Hecho: vistos en 26.3 |

## Fase 6B · Discos y terminal — probada en el banco y vista en el cliente

Plan `docs/superpowers/plans/2026-12-28-utilities-fase6b-discos-terminal.md` (spec `2026-12-28-utilities-fase6b-discos-terminal-design.md`, aprobada por Sack).
Sin publicar ni desplegar: Storage sale a la venta con la 6C. Detalle en `QA.md`, «Fase 6B».

| Criterio | Estado |
|---|---|
| Cientos de objetos distintos en un bloque, sin perder un dato | Hecho: banco `raros` y `cien` |
| Un disco copiado no duplica, y uno perdido se rescata | Hecho: banco `copias`, `restaura`, `suelo` y `rescate` |
| Guardar el inventario con un clic, cada cosa en su sitio | Hecho: banco `terminal` y `dos` |
| La lista de personas no abre nada ajeno | Hecho: banco `personas` y `gp` |
| La red en la mano, dentro del alcance | Hecho: banco `inalambrica` |
| El monitor cuenta también lo que no está cargado | Hecho: banco `monitor` y `lejos` |
| Actualizar no cambia nada | Hecho: desde los mundos de la 5D y la 6A |
| Tiempos de las unidades y los monitores | Hecho: dentro de los topes |
| Modelos y menús dibujados | Hecho: vistos en 26.3, salvo una fila llena de la lista de personas |

## Fase 6A · Almacenes — probada en el banco y vista en el cliente

Plan `docs/superpowers/plans/2026-12-28-utilities-fase6a-almacenes.md` (spec `2026-12-28-utilities-fase6-almacenamiento-design.md`, aprobada por Sack).
Sin publicar ni desplegar: Storage sale a la venta con la 6B y la 6C. Detalle en `QA.md`, «Fase 6A».

| Criterio | Estado |
|---|---|
| Miles de un objeto en un bloque, sin perder ni duplicar | Hecho: banco `cien`, `dos` y 20 cortes |
| Se guarda y se saca por el frente, y un golpe ahí no rompe | Hecho: banco `mano` y `seis` |
| Una sola red con el indexador, sin insertador | Hecho: banco `red` y `lejos6a` |
| Cofres mejorables sin vaciarlos | Hecho: banco `mejora` |
| Las papeleras no borran nada que no se marque | Hecho: banco `basura` |
| Actualizar no cambia nada | Hecho: desde el mundo de la 5D |
| 500 frentes quietos, menos de 1 ms | Hecho: +0,4 ms |
| Indexador con 512 contenedores sin subir 5 ms ningún tick | Sin confirmar: de media +0,3 ms, con ticks sueltos altos también con el menú cerrado |
| Modelos y menús dibujados | Hecho; vistos en el cliente 26.3 |

## Fase 5D · Indexador — probada en el banco y vista en el cliente

Plan `docs/superpowers/plans/2026-12-26-utilities-fase5d-indexador.md` (spec `2026-12-26-utilities-fase5d-indexador-design.md`, aprobada por Sack).
A la venta desde el 2026-12-27 con Transport 1.0.0 (4.99 USD / 99.99 MXN) y la base 1.1.0 y en el servidor de Sack desde ese día. Detalle en `QA.md`, «Fase 5D» y «Jars de venta 1.1.0».

| Criterio | Estado |
|---|---|
| Todos los cofres de la red en un menú, con buscador, y sacar de ahí | Hecho: banco `almacen` e `idioma` |
| Cofres dobles, shulkers, almacenes de Furniture y contenedores de otros plugins | Hecho: banco `muebles`, `shulker` y `cajon` |
| Lo de lejos se ve y se saca sin ir, y su chunk se suelta | Hecho: banco `lejos`, `cortado` y `apagado` |
| Nadie ve ni saca lo que no es suyo | Hecho: banco `amigo` y `gp` |
| Ni una caída pierde o duplica más que lo del último segundo | Hecho: banco `cortes5d` |
| Actualizar no cambia nada | Hecho: desde la 1.0.0 en 26.3 y desde la 5C |
| 512 cofres dobles llenos: menos de 5 ms en un tick con el menú abierto y de 0,1 ms con él cerrado | Hecho: 5,0 y 0,05. La primera apertura tras arrancar, dos ticks de 25-35 ms |
| Modelo y dos menús dibujados | Hecho; vistos en el cliente 26.3 |

## Fase 5C · Enlaces y señales — probada en el banco

Plan `docs/superpowers/plans/2026-12-26-utilities-fase5c-enlaces.md` (spec `2026-12-26-utilities-fase5c-enlaces-design.md`, aprobada por Sack).
A la venta y desplegada el 2026-12-27. Detalle en `QA.md`, «Fase 5C».

| Criterio | Estado |
|---|---|
| Una mina del Nether surte una fábrica del mundo principal | Hecho: banco `mina` |
| Con un lado sin cargar se para, lo dice y sigue solo | Hecho: banco `parar` |
| Ni una caída pierde o duplica nada entre los dos mundos, energía incluida | Hecho: banco `cortes5c`, 25 exactos, y 5 más con la fábrica |
| Nadie ve las coordenadas de otro | Hecho: banco `amigo` |
| Actualizar no cambia nada | Hecho: desde la 1.0.0 en 26.3 y desde la 5B |
| 100 enlaces y 1 000 cables de señales suben los ticks menos de 2 ms | Hecho, justo: +1,98 ms |
| Quietos, menos de 0,1 ms nuestros | No: 0,15 ms con los 1 000 cables apagados |
| Modelos y cuatro menús dibujados | Hecho |

## Fase 5B · Conductos de fluidos y experiencia — probada en el banco y vista en el cliente

Plan `docs/superpowers/plans/2026-12-26-utilities-fase5b-fluidos.md` (spec `2026-12-26-utilities-fase5b-fluidos-design.md`, aprobada por Sack).
A la venta y desplegada el 2026-12-27. Detalle en `QA.md`, «Fase 5B».

| Criterio | Estado |
|---|---|
| Varios líquidos por la misma red y cada destino con el suyo | Hecho: banco `liquidos` |
| Ni una caída pierde o duplica líquido, experiencia u objetos | Hecho: banco `cortes5b`, 20 exactos, y 5 más con la fábrica |
| Todo por un solo tipo de conducto, energía incluida | Hecho: banco `universal` |
| Válvula con señal, líquido y límite, con menos del 5 % de error | Hecho: banco `valvula`, 1,8 % |
| Actualizar no cambia nada | Hecho: desde la 1.0.0 en 26.3 y desde la 5A |
| 1 000 conductos y 100 tanques suben los ticks menos de 2 ms | Hecho: +1,09 ms; con universal, +1,04 |
| Modelos y menús dibujados | Hecho; vistos en el cliente 26.3 |

## Fase 5A · Tuberías de objetos — probada en el banco y vista en el cliente

Plan `docs/superpowers/plans/2026-12-26-utilities-fase5a-objetos.md` (spec `2026-12-25-utilities-fase5-transporte-design.md`, aprobada por Sack).
Base 1.1.1 a la venta desde el 2026-12-27 (buscar sin salir del indexador; sección `indexer` del config al actualizar) y en el servidor de Sack desde ese día.

Base 1.1.0 y RPGRoll-Utilities-Transport 1.0.0, a la venta y desplegadas el 2026-12-27. Detalle en `QA.md`, «Fase 5A».

| Criterio | Estado |
|---|---|
| Ni una caída pierde o duplica un objeto, tampoco en un cofre del juego | Hecho: banco, 58 `docker kill` exactos |
| De cofre a cofre pasando por máquinas, generadores y una de varios bloques | Hecho: banco `fabrica` |
| Prioridad, turnos, equilibrado, filtros, cantidad y redstone | Hecho: banco `menus`, `red` y `reparto` |
| Cofres ajenos, con llave y de botín, sin tocar | Hecho: banco `permiso` y `cofres` |
| Actualizar desde la 1.0.0 no cambia nada | Hecho: banco `actualiza`, en 26.3 |
| 1 000 tuberías y 100 extremos suben los ticks menos de 2 ms, y quietos menos de 0,3 | Trabajando, hecho: +1,48 ms. Quietos, no: +0,62, lo que cuesta enseñar 1 100 modelos; la red en sí, unos 0,05 |
| Modelos y cuatro menús dibujados | Hecho; vistos en el cliente 26.3 |

## Fase 4E · Cuatro máquinas de varios bloques — probada en el banco y en el cliente 26.3

Plan `docs/superpowers/plans/2026-12-25-utilities-fase4e-multibloques.md` (spec `2026-12-25-utilities-fase4e-multibloques-design.md`,
aprobada por Sack). 1 142 pruebas unitarias en verde. Con ella están las 41 máquinas. Detalle en `QA.md`, «Fase 4E».

| Criterio | Estado |
|---|---|
| Cuatro máquinas y dos carcasas, con modelo suelto, montado y en marcha y menú dibujado | Hecho |
| Romper, borrar o descargar una parte no pierde ni duplica nada | Hecho: banco `piezas`, `chunks`, `worldedit` y `cortes` (diez) |
| Para cables, vecinas y clics es un solo bloque | Hecho: banco `vecinas` y `cadena` |
| Piezas de otra persona, solo con confianza en los dos sentidos | Hecho: banco `duenos` |
| Actualizar desde la 4D-2 no pierde nada | Hecho: banco `conservado` |
| 20 máquinas suben los ticks menos de 2 ms | Hecho: 0,86 ms de media con ellas y sin ellas |
| Montar la de 44 piezas, en 5 ms como mucho | Hecho en 16 de 18; dos ticks sueltos de 6,2 y 15,5 ms, sin causa confirmada |
| Cliente visto | Hecho en 26.3 el 2026-12-25: fantasma, montaje, los cuatro modelos, de noche, menús y plano |

### Siguiente
A la venta desde el 2026-12-25 en acceso anticipado: RPGRoll-Utilities 14.99 USD / 299.99 MXN y RPGRoll-Utilities-Machines 4.99 USD / 99.99 MXN,
con fichas, capturas y la página `docs.sackito.online/utilities`. En producción (Sackito) desde ese día. Sigue la fase 5 (Transport).

## Fusión de los archivos instalados — probada en el banco

Plan `docs/superpowers/plans/2026-12-25-utilities-fusion-archivos.md` (spec del mismo día, aprobada por Sack). Al actualizar, los archivos
de datos reciben lo nuevo entrada por entrada sin tocar lo que cambió el dueño. 1 161 pruebas en la base y 40 en Machines. Detalle en
`QA.md`, «Fusión de los archivos instalados». Sin nada que ver en el cliente.

## Fase 4D-2 · Ocho máquinas que tocan el mundo — probada en el banco y en el cliente

Plan `docs/superpowers/plans/2026-12-24-utilities-fase4d2-mundo.md` (spec `2026-12-24-utilities-fase4d-design.md`). 1 079 pruebas
unitarias en verde. Con ella la 4D queda completa: 37 de las 41 máquinas. Detalle en `QA.md`, «Fase 4D-2».

| Criterio | Estado |
|---|---|
| Ocho máquinas con modelo parado y en marcha y menú dibujado, y los menús del filtro y del detector | Hecho |
| Nada ajeno se toca: terrenos, ítems con dueño y animales o menas de otros plugins | Hecho: banco `terreno`, `recolector` y `vecinos` |
| Una caída no duplica ítems ni experiencia | Hecho: banco `matanza`, diez cortes |
| Con su dueño fuera se paran en un segundo | Hecho: banco `fuera` y `detector` |
| Actualizar desde la 4D-1 no pierde nada | Hecho: banco `conservado` |
| 100 máquinas suben los ticks menos de 2 ms | Hecho: 0,34 ms de media |
| Cliente visto | Hecho en 26.3: modelos, seis caras, brillo del detector y menús. Mayús+clic, solo con bots |

## Fase 4D-1 · Siete máquinas que trabajan con lo de dentro — probada en el banco y en el cliente

Plan `docs/superpowers/plans/2026-12-24-utilities-fase4d1-interiores.md` (spec `2026-12-24-utilities-fase4d-design.md`, aprobada por
Sack). 974 pruebas unitarias en verde. Con ella van 29 de las 41 máquinas. Detalle en `QA.md`, «Fase 4D-1».

| Criterio | Estado |
|---|---|
| Siete máquinas con modelo parado y en marcha y menú dibujado, y los menús del patrón y del clasificador | Hecho |
| Un ítem sale igual salvo lo que se le cambia | Hecho: banco `reparar` y `encantar` |
| Ni un punto de experiencia ni un ítem de más o de menos, tampoco tras una caída | Hecho: banco `xp` y `cortes` |
| El desencantador se apaga con RPGRoll-Enchantments sin perder lo de dentro | Hecho: banco `rival` y `sinrival` |
| Actualizar desde la 4C-2 no pierde nada | Hecho: banco `conservado` |
| 100 máquinas suben los ticks menos de 2 ms | Hecho: 0,32 ms de media |
| Cliente visto | Hecho en 26.3: modelos, menús, patrón, caras y experiencia. Mayús+clic, solo con bots |

## Fase 4C-2 · Nueve máquinas y la cadena hasta T5 — probada en el banco y en el cliente

Plan `docs/superpowers/plans/2026-12-24-utilities-fase4c2-maquinas.md` (spec `2026-12-12-utilities-fase4c-design.md`). 873 pruebas
unitarias en verde. Con ella la 4C queda completa: 22 de las 41 máquinas. Detalle en `QA.md`, «Fase 4C-2».

| Criterio | Estado |
|---|---|
| Nueve máquinas, cada una un archivo de `blocks/`, con modelo parado y en marcha y menú dibujado | Hecho |
| Todo lo de Utilities se puede fabricar desde cero | Hecho: prueba unitaria y banco `recetas` y `mesa` |
| Ningún mineral pasa de 4 por la cadena entera; fabricar y reciclar pierde | Hecho: pruebas unitarias |
| Elegir receta cuando con lo mismo salen varias cosas | Hecho: banco `elegir` |
| Actualizar no pierde nada, desde la 4C-1 y desde antes | Hecho: banco `conservado` |
| 100 máquinas nuevas sin efecto en los ticks | Hecho |
| Cliente visto | Hecho: 26.3, los nueve modelos (parados y en marcha) y los nueve menús |

### Pendientes
- `rpgutilities.tier.4`, igual que en la 4C-1 (abajo).

## Fase 4C-1 · Niveles T4 y T5 — probada en el banco y en el cliente

Plan `docs/superpowers/plans/2026-12-12-utilities-fase4c1-niveles.md` (spec `2026-12-12-utilities-fase4c-design.md`,
aprobada por Sack).
858 pruebas unitarias en verde. Niveles 1 a 5 en bloques, materiales, energía y `MachineSpec`; 1 a 4 en recetas de mesa.
Cinco dispositivos (cables IV y V, acumuladores cuántico y estabilizado, mesa cuántica) y 14 materiales, con arte aprobado
por Sack el 2026-12-12. Detalle en `QA.md`, «Fase 4C-1».

| Criterio | Estado |
|---|---|
| Niveles 1–5 (bloques, materiales, energía, `MachineSpec`), 1–4 en recetas de mesa; 0 y 6 rechazados | Hecho (pruebas unitarias) |
| Cifras de T4 y T5 las de BALANCE; T1–T3 sin cambios | Hecho: banco `t4` (10 000 000 y 100 000 000 RE; paso 10 000 y 50 000) |
| Cinco dispositivos y 14 materiales con nombre en tres idiomas y arte aprobado | Hecho; `/rpgu give` de todos en el banco |
| La mesa cuántica se fabrica en la avanzada y fabrica recetas T4 | Hecho: banco `mesa` 8/8 (10 000 y 100 000 RE) |
| Un servidor de antes actualiza sin perder nada colocado | Hecho: banco `conservado` 4/4 |
| Banco PASS y cliente visto | Banco PASS salvo `permisos` (sin plugin de permisos en el banco); cliente 26.3 PASS el 2026-12-13 |

### Pendientes
- `rpgutilities.tier.4` sin probar en el banco: hace falta un plugin de permisos (LuckPerms descarga sus librerías al
  arrancar). La regla la cubre `PlacementRulesTest`.

## Dispositivos de la base en YAML — probada en el banco; en main y en GitHub

Plan `docs/superpowers/plans/2026-12-04-utilities-dispositivos-yaml.md` (spec del mismo día, aprobada por Sack). Worktree
`E:\Dev\scratchpad\rpgroll-utilities-dy`, sin commits (instantáneas de árbol en el ledger). 824 pruebas unitarias en verde. Los
15 dispositivos que la base registraba en código salen de `blocks/<id>.yml`, con sus cifras, combustibles, nombres y receta.
Detalle en `QA.md`, «Dispositivos de la base en YAML».

| Criterio | Estado |
|---|---|
| Los 15 salen de `blocks/` con las cifras, recetas, nombres y arte de hoy | Hecho con bots; el nombre, con el jar del arreglo (`recarga` 7/7) |
| Un generador o un cable copiados funcionan con sus propios números | Hecho: `gen_coal_mk2` da 40 RE/t; `cable_super` se une a los de serie y manda el más lento |
| Nada colocado se pierde ni cambia al actualizar | Hecho: los 2 873 dispositivos de la base del banco, idénticos |
| Las tres mesas existen siempre | Hecho: sin su archivo o con otro `type`, la del jar, con aviso; la receta de la T1 existe tras reiniciar (`primera`) |

### Pendientes
- Arreglados después de integrar (revisión final, M3 y M4, 828 pruebas; banco `cifras` 6/6): un combustible que deje de existir en
  Minecraft se salta con aviso y el generador sigue con los demás, y a un generador de serie al que le falte una cifra se le
  da la del jar. Una copia con otro nombre sigue necesitando sus cifras: no hay archivo de serie del que sacarlas.
- Arreglado (830 pruebas; banco con el jar `fb12dc34…`: 0 avisos en el arranque, antes 13): una receta cuyo id ya trajo un archivo leído antes
  (el `recipes.yml` instalado va primero y gana) ya no sale como «id no válido o reservado». Si es la misma receta, no avisa;
  si es otra, avisa con su propio texto (`duplicate`). Vale para mesas y máquinas.
- El líquido de un generador de combustión colocado con la 4B-2 se conserva al actualizar y se quema entero (banco `liquido1`
  y `liquido2`).
- MariaDB 11.8 y varios jugadores a la vez probados en el banco el 2026-12-08 (`QA.md`, «MariaDB y varios jugadores»). Arreglado
  allí: tras caerse la base, Utilities no reabría la conexión mientras hubiera trabajo cada menos de 60 s.
- Cliente 26.3 PASS el 2026-12-08 (`QA.md`): dispositivos en YAML, los seis menús de la 4B-2 y el recetario con fluidos.
  Lo que encontró (icono de estación en RPGRoll-Recipes, títulos largos) está arreglado y visto en el cliente, igual que los
  usos de los fluidos y `/rpgu trust` sin caché (2026-12-21).


## Fase 4B-2 · Fluidos — probada en el banco y en el cliente; en main y en GitHub, sin publicar

Plan `docs/superpowers/plans/2026-12-03-utilities-fase4b2-fluidos.md` (diseño de la 4B, 5.2 a 5.4 y 8). Worktree
`rpgroll-utilities-f4b2`. 798 pruebas unitarias en verde. Fluidos virtuales con su tabla, cubos, paso por las caras, tres
tanques, una bomba, el generador de combustión, salidas con suerte y ocho máquinas. Sack aprobó el arte y la compilación de los
jars de desarrollo el 2026-12-04. En main el 2026-12-04 (d3486022, avance rápido desde el worktree) y subida
a GitHub con su permiso. Detalle en `QA.md`, «Fase 4B-2».

| Criterio | Estado |
|---|---|
| Una cadena bomba → tanque → destilador → purificadora da las cantidades exactas | Hecho con bots: 8 minerales, 24 polvos, 80 000 RE |
| Líquido que no se pierde ni se duplica en una caída | Hecho: cuatro `docker kill` a medio paso, siempre 16 000 mB |
| La bomba respeta las protecciones | Hecho con GriefPrevention |
| El combustible rinde más que quemar el carbón, sin pasarse | Hecho: 42 000 RE netos por carbón frente a 32 000 |
| 100 máquinas con menos de 1 ms de media | Hecho: +0,16 a +0,24 ms, con 20 bombas más (`perf/fase4b2.md`) |

### Pendientes de la fase 4B-2
- Revisión final hecha (revisor nuevo): sin críticos; el importante (el agua automática ocupaba los dos depósitos de la extrusora y
  la lava ya no entraba) está arreglado con prueba y comprobado en el banco. Quedan los menores de la lista siguiente.
- Menores de la revisión, sin tocar:
  - `validate` dice que las salidas `extra` caben en las ranuras, pero no lo mira: con menos ranuras que ítems distintos, la receta
    carga y la máquina se queda en `OUTPUT_FULL`.
  - Con un menú de dispositivo abierto, los clics sencillos en el inventario propio se permiten aunque otro plugin los hubiera
    cancelado antes (por ejemplo, la brújula bloqueada de RPGRoll-Extras se puede cambiar de sitio). No duplica nada.
  - La cabecera de los ocho YAML con fluidos da a entender que `recover` entrega también el líquido escondido: solo da los ítems.
  - Los generadores de lava y de combustión queman lo que tengan aunque ese fluido se haya borrado de `fluids.yml`.
  - `fluids.yml` admite `bucket: BUCKET` y dos fluidos con el mismo cubo o bloque (gana el primero), sin avisar.
  - Una caída entre el guardado del mundo y el de la base puede devolver una fuente que la bomba ya sacó.
  - Al cargar un chunk hay una consulta de fluidos por dispositivo, también para los que no tienen depósitos.
  - Cada tirada de suerte crea un generador aleatorio nuevo.
  - Con dos depósitos de entrada de distinto tamaño, una receta que solo cabe en el grande se para si el fluido entró en el pequeño.
    Los bloques que vienen de fábrica los tienen iguales.
- Un servidor ya instalado no recibía la receta del generador de combustión: desde los dispositivos en YAML viene en su archivo.
- Los fluidos sin cubo (agua destilada, crudo, combustible y metales) no se pueden sacar a mano, solo por una cara.
- Los tanques llenos se ven igual lleven lo que lleven. Teñirlos con el color del líquido es un cambio pequeño aparte.
- Arreglado: en RPGRoll-Recipes, los «usos» de un fluido que nadie gasta enseñaban los de otros, porque comparten el ítem
  del icono (la clave del modelo lleva ahora su tinte).
- Sin probar: MariaDB, jugadores a la vez y otras protecciones. Faltan jar de venta y tienda: no autorizados.


## Fase 4B-1 · Bloques en YAML — probada en el banco y en el cliente; en main y en GitHub, sin publicar

Plan `docs/superpowers/plans/2026-12-03-utilities-fase4b1-bloques-yaml.md` (diseño de la 4B,
`docs/superpowers/specs/2026-12-03-utilities-fase4b-fluidos-design.md`, 5.1 y 8). Worktree `rpgroll-utilities-f4b`.
641 pruebas unitarias en verde. Cada máquina es un archivo `blocks/<id>.yml` que el dueño puede editar, añadir o quitar;
las cinco de la 4A ya vienen así y funcionan igual. Jars de desarrollo compilados con permiso de Sack el 2026-12-03 y
probados en el banco `utilities-qa-f4b` (26.1.2 con bots, todo PASS) y con el cliente de Sack en 26.3 (arte genérico de
un bloque nuevo y arte de la 4A, PASS). Sack aprobó el arte genérico ese día. Detalle en `QA.md`, «Fase 4B-1».

### Pendientes de la fase 4B-1
- Revisión final hecha (revisor nuevo): sin críticos; los dos importantes (ítem perdido al colocar una máquina de un
  bloque quitado y duplicado con `recover` durante una rotura) arreglados con pruebas. Los jars del banco son de antes de
  esos arreglos. Doce menores anotados para después. En main el 2026-12-03 (76fcd07e, avance rápido desde el worktree);
  641 pruebas en main. En GitHub desde ese día.
- Rendimiento: con 40 bloques, `/rpgu reload` tarda 640–870 ms y el arranque de Machines unos 470 ms; el objetivo era
  200 ms. Casi todo era `GainCheck` (4A). **GainCheck incremental (2026-12-04, en main):** guarda las recetas
  aceptadas como pasos sin repetir y mira solo lo alcanzable desde la candidata; mismo veredicto (prueba al azar contra el
  control de antes) y unas 10 veces menos tiempo de control. En el banco (2026-12-08), con los bloques en disco Linux,
  `/rpgu reload` tarda 139 ms de serie y 170 ms con 40 bloques; lo que queda es leer archivos (`perf/fase4b1.md`).
  Después (2026-12-08): la recarga ya no vuelve a leer las carpetas `blocks/` para enseñar sus problemas, y el archivo de
  serie de cada bloque se lee del jar una sola vez. En el mismo banco, 78 ms de serie y 84 ms con 40 bloques.
- Con un `blocks/*.yml` roto, el aviso de recetas habla de «la sección 'recipes' o 'machines'» (texto del formato viejo).
- Sin probar: MariaDB y los avisos del dueño en 26.3.

## Fase 4A · Primeras cinco máquinas — probada en el banco y en el cliente; en main y en GitHub, sin publicar

Módulo nuevo `utilities-machines` (0.1.0) y cambios en `utilities`, en main y en GitHub desde el 2026-12-03 (14e1d88d). 587
pruebas unitarias en verde. Jars de desarrollo compilados con permiso de Sack el 2026-12-02 y probados en el banco
`utilities-qa-f4` y con el cliente de Sack el 2026-12-03 (`QA.md`, «Fase 4A»). Sack aprobó el arte ese día. La revisión final no encontró fallos críticos; los dos
importantes (coste de una cadena llena y guardados de más al descargar chunks) y un desbordamiento están corregidos con
pruebas.

| Criterio de aceptación (PROJECT_PLAN) | Estado |
|---|---|
| 100 máquinas procesando a la vez con MSPT medido | Hecho en 26.1.2: +0,22 ms de media, y +0,5 ms con todas llenas (`perf/fase4.md`) |
| Una mejora de velocidad sube el consumo según la tabla | Hecho: unitarias y banco, con 0 a 4 mejoras |
| No hay multiplicadores ilimitados | Hecho: paralelo hasta 4, duración mínima de 5 ticks y control de recetas con ganancia al cargar |
| Mejoras y caras configurables | Hecho con bots y en el cliente (meter con Mayús+clic, solo con bots) |

### Pendientes de la fase 4A
- Sin ver en el cliente: Mayús+clic para meter ítems (lo cubren los bots), una cadena montada desde cero y la
  fundidora, la compactadora y la prensa encendidas.
- Para después (Sack, 2026-12-03): piezas que se mueven mientras la máquina trabaja (engranaje, pistón, rodillos), con un
  segundo ItemDisplay y transformaciones interpoladas, solo con jugadores cerca. Hoy solo hay texturas animadas.
- Lo decide Sack: si en una máquina pública cualquiera puede llevarse las mejoras y cambiar las caras, como ahora.
- Si la base rechaza un guardado y el servidor cae antes del siguiente (30 s), un paso entre máquinas puede quedar a medias
  (`SECURITY.md`).
- Sin medir: 26.3, MariaDB y jugadores a la vez.
- Faltan jar de venta y tienda: no autorizados. La venta llega con las 41 máquinas (4A a 4E, `PROJECT_PLAN.md`).

## Fase 3 · Recetas y mesas — probada en el banco y en el cliente; en main y en GitHub, sin publicar

Código de la fase 3 en main (880f27f7; el jar aún dice 0.1.0). 469 pruebas unitarias en
verde. Jars de desarrollo compilados con permiso de Sack el 2026-12-01 y el 2026-12-02 (el segundo, con el cierre por
distancia y los fondos dibujados), y probados en el banco `utilities-qa-f3` y en el cliente de Sack (`QA.md`, «Fase 3»).
Sack aprobó el arte de las mesas el 2026-12-01 y el de los fondos de los menús el 2026-12-02.

| Criterio | Estado |
|---|---|
| Llegar de ítems vanilla a la T3 sin comandos | Hecho con bots en 26.1.2: 393 ítems vanilla y 69 000 RE (`BALANCE.md`) |
| Las 45 recetas gastan y dan lo exacto, con clic y Mayús+clic | Hecho con bots (A3), con paradas exactas por ingredientes, RE y espacio. Mayús+clic sin ver en el cliente |
| Ningún ingrediente parecido se gasta | Hecho: 11 variantes (A5) y la primera mesa con un comprimido o una piedra con nuestro id (A1) |
| Nadie saca ítems de los menús al recargar o parar | Hecho para Utilities (B1, B3). Falla en el visor de RPGRoll-Recipes 1.1.9 (C7): no es de Utilities |
| Recetas en RPGRoll-Recipes | Hecho: 106 fuentes en 26.1.2 y 26.3 (C1–C5) |
| Carga de referencia | 26.1.2: media 2,631 ms frente a 2,444 de la fase 2 (+8 %, una sola muestra). 26.3 sin medir |

### Pendientes de la fase 3
- Sin probar: desactivar solo Utilities (B2) y RPGRoll-Recipes en marcha (C6), porque PlugMan no está autorizado; la carga
  en 26.3; y en el cliente, Mayús+clic, el menú de confirmar, el fondo del visor básico y el parpadeo de dos mesas
  iguales juntas.
- Lo decide Sack: un bloque encima de una mesa tapa la parte alta de su modelo.
- Fuera de Utilities, en RPGRoll-Recipes 1.1.9: su visor no se cierra al desactivar el plugin (C7) y enseña las mesas
  sin su modelo (`RecipeGUI.java:115`).
- `menus.pack: auto` solo pone los fondos a quien tiene cargado el paquete de SackResourcePack; los demás ven cofres
  normales.
- La 0.3.0 y la versión del jar están sin decidir: el jar sigue diciendo 0.1.0.
- En main y en GitHub desde el 2026-12-02 (880f27f7 y 845a988c), con permiso de Sack. Sin jar de venta y sin tienda.

## Fase 2 · Energía y materiales — probada en el cliente, con F1–F5 corregidos; en main y en GitHub, sin publicar

Código de la fase 2 en el módulo `utilities` (0.2.0 sin publicar; el jar aún dice 0.1.0), en main. 328 pruebas
unitarias en verde. Jar de desarrollo compilado el 2026-11-29 con permiso de Sack y probado en el banco de la tarea 12
(`QA.md`, sección «Fase 2», y `perf/fase2.md`). El jar actual del banco, con F1 a F5, es del 2026-11-30 (también con
permiso).

| Criterio de aceptación (PROJECT_PLAN) | Estado |
|---|---|
| Una red de 200 cables reparte bien por prioridad y por turnos | Hecho en 26.1.2 con bots: partes iguales, conservación exacta y orden productor → consumidor → almacén. Todos los tipos del juego tienen prioridad 0: la prioridad entre consumidores solo la cubren las unitarias |
| Romper un cable a la mitad parte la red sin recalcular el resto | Hecho: la mitad mayor conserva el id, la otra es nueva y una tercera red no cambia. Rotura de un golpe con clic izquierdo de un bot |
| La energía persiste tras reiniciar y tras `docker kill`, con la pérdida de hasta 30 s documentada | Hecho. Con `docker kill` se vuelve al último volcado. La carga de los ítems ya no solo va en el volcado periódico: también se escribe en cada guardado inmediato (descarga del chunk, cierre del menú y rotura). Una estación en DRAIN rota o descargada justo antes de la caída no crea RE (suma 10 000 = 10 000) |
| Comprimir y descomprimir es exacto | Hecho: mayúsculas+clic en bloque en la mesa, crafter por pulsos e ida y vuelta de 9^5 con 59 049 en cada paso |
| Carga de referencia (1200 dispositivos y 20 redes de 100 nodos) | Medida: 26.1.2 media 2,44 ms y p95 3,28; 26.3 media 2,62 ms y p95 3,36. El ciclo de energía cuesta ~0,5 ms cada 10 ticks |

### Pendientes de la fase 2
- Prueba en el cliente: hecha el 2026-11-30 en 26.3 (`QA.md`, «Prueba en el cliente»). Todo PASS salvo F3 y F4, que
  pasaron en la segunda pasada con el jar corregido. Lo que quedó sin probar está en esa sección.
- **F3** (QA.md): los modelos salían negros porque el portador opaco deja el display sin luz. Corregido en el código el
  2026-11-30 (portador de rejilla de cobre encerada), con pruebas unitarias, y visto en el cliente ese día.
  Cambiar el portador después de vender rompería las piezas colocadas. La revisión
  independiente de F3 y F4 encontró F5.
- **F4** (QA.md): nombres y descripciones en cursiva. Corregido en el código el 2026-11-30 y visto en el
  cliente ese día; sin prueba unitaria.
- **F5** (QA.md): paneles solares apilados, dispensador con agua, ítems con el portador anterior y un resto de cursiva.
  Corregido en el código el 2026-11-30, con pruebas salvo la cursiva, y comprobado en el banco y en el cliente. El color
  blanco de los nombres de confianza es posterior al jar del banco.
- **F1** (QA.md): corregido en el código el 2026-11-30, con prueba unitaria. Agachado y con un bloque en la mano, el
  clic derecho coloca contra el dispositivo en vez de abrir su menú. Comprobado en el
  cliente el 2026-11-30.
- **F2** (QA.md): los generadores encendidos mostraban el modelo apagado. Corregido en el código el 2026-11-30, con
  pruebas unitarias, y comprobado por RCON y en el cliente en 26.3.
  El coste de redibujar muchos generadores a la vez está sin medir.
- I3, medido con los redibujos ya agrupados (el arreglo iba en el jar del banco): la descarga de un chunk con 256
  cables da un tick de ~12 ms y la carga uno de 6–9 ms. Cada cambio de confianza en la carga, uno de 8–15 ms. Son picos que quedan tras el arreglo, aceptados para la 0.2.0: no pasan
  de los 50 ms de un tick, pero un jugador puede provocarlos.
- Dos piezas de dueños distintos solo se unen con acceso en las dos puntas: PUBLIC en las dos, o TRUSTED con
  confianza mutua. Los brazos se dibujan también hacia una pieza ajena no unida (solo visual).
- `/rpgu reload` aplica el intervalo y la pérdida de la red, pero no la transferencia de los cables ni las
  capacidades: eso pide reiniciar.
- En main (5c7a7dcd) y en GitHub. Sin jar de venta y sin tienda: no autorizados.

## Fase 1 · Núcleo — cerrada con pendientes

Código de la fase 1 en el módulo `utilities` (versión 0.1.0, sin publicar). Jar de desarrollo compilado el 2026-11-26
(`./gradlew :utilities:jar -Prpgroll.dev=true`) y probado en el banco de la tarea 13 (`QA.md`, `perf/fase1.md`).

| Criterio de aceptación | Estado |
|---|---|
| Poner, romper, recargar y reiniciar sin perder estado | Hecho en 26.1.2-74 con bots (3.1–3.3, también repetido); en 26.3-262 por RCON sobre el mundo subido |
| Apagado brusco a mitad de una rotura | Hecho: halt tras el diario → `reverted`, sin duplicado. También la caída tras colocar un ítem ligado (re-ligadura) y el caso de las dos cosas (`device.copy-rejected`) |
| Pistones, explosiones y tolvas | Hecho (26.1.2) |
| Pruebas unitarias (aritmética saturada, migraciones, diario) | Hechas en las tareas 1–12 |
| Carga de referencia (1200 dispositivos) | Medida en 26.1.2 y 26.3: media 1,4–1,6 ms, p95 2,1 ms; pico del volcado de 55–178 ms, ~1–17 ms tras B1 |

### Pendientes de la fase 1
- Pico del tick del volcado: arreglado (B1) y re-medido el 2026-11-28 en 26.3: de 55–132 ms a ~1–2 ms (solo datos) y
  17 ms con inventarios cambiados (`perf/fase1.md`). B2 (estados ON/OFF) arreglado y comprobado.
- Pruebas con bots en Paper 26.3: mineflayer 26.1 + ViaBackwards 5.12.3 no puede moverse ni colocar (expulsión
  «Invalid move player packet»). En 26.3 se probó por RCON: arranque, subida del mundo, 1200 activos, inventarios,
  ticks, backup y `//set air` + recarga (fila rota). Falta un cliente 26.3 (bot actualizado o cliente real).
- MySQL sin probar en banco.
- Sin hacer el paso 6 (jar sin `-Prpgroll.dev`) ni el 7 (commit): no autorizados.

| Tarea | Estado |
|---|---|
| Inspeccionar los proyectos (RPGRoll, Lib, Machines, Structures, Recipes, Items, Magic, Extras) | Hecho |
| Verificar la versión de Paper y el JDK | Hecho (26.3 build 262, Java 25) |
| Definir la arquitectura | Borrador en ARCHITECTURE.md |
| Catálogo maestro | Borrador en FEATURES.md |
| Criterios de aceptación | PROJECT_PLAN.md |
| Aprobación del diseño por Sack | Aprobado (2026-11-25) |
| Plan de la Fase 1 | `docs/superpowers/plans/2026-11-25-utilities-fase1-nucleo.md` (13 tareas), pendiente de revisión |

## Código

Módulos `utilities` y `utilities-machines` (1.0.0, sin publicar). Las máquinas se definen en `blocks/*.yml` desde la 4B-1. Solo existen los jars de desarrollo, que se saltan la licencia con `-Drpgroll.devmode=true`.

## Bloqueos y riesgos conocidos

- La Lib 1.1.14 y los cambios de otras sesiones en `common/` están sin commit. Utilities no toca la Lib
  hasta que se commiteen.
- La integración con RPGRoll-Structures espera a su API pública (plan 4 de Structures).
- Main corre Paper 26.1.2 por EssentialsX: Utilities se compila contra la API 26.1.1, igual que el resto.

## Registro

- 2026-12-24: fase 4D-1 (siete máquinas que trabajan con lo de dentro). Banco `utilities-qa-4d1`: todo PASS; cliente 26.3 PASS.
- 2026-12-25: fase 4D-2 (ocho máquinas que tocan el mundo). Banco `utilities-qa-4d2`: todo PASS; cliente 26.3 PASS.
- 2026-12-24: fase 4C-2 (nueve máquinas). Banco `utilities-qa-4c2`: todo PASS; cliente 26.3 PASS.
- 2026-12-12/13: fase 4C-1 (niveles T4 y T5).
  - Tareas 1–5 en el worktree `rpgroll-utilities-4c`; arte aprobado por Sack el 2026-12-12.
  - Banco `utilities-qa-4c1`: `antes`, `actualizar`, `conservado`, `nuevos`, `t4` y `mesa` PASS; `permisos` sin probar
    (sin plugin de permisos en el banco).
- 2026-12-03/04: fase 4B-2 (fluidos).
  - Tareas 1–11 en el worktree `rpgroll-utilities-f4b2`; arte aprobado por Sack el 2026-12-04.
  - Banco `utilities-qa-f4b2`: todo PASS en 26.1.2 con bots. Dos arreglos: el nombre del generador de combustión y los clics
    simples en el inventario propio con un menú abierto.
  - Cliente de Sack en 26.3: PASS en modelos, menús, cubos, reloj de la extrusora y bomba.
  - Revisión final de un revisor nuevo: un importante arreglado (798 pruebas). En main (d3486022) y en GitHub.
- 2026-12-03: fase 4B-1 (bloques en YAML).
  - Tareas 1–7 en el worktree `rpgroll-utilities-f4b`; arte genérico aprobado por Sack.
  - Revisión final: dos importantes arreglados con pruebas (641 pruebas).
  - En main y en GitHub el 2026-12-03 (76fcd07e); 641 pruebas en main.
  - Banco `utilities-qa-f4b`: todo PASS en 26.1.2 con bots; arreglado `recover` con contenido escondido.
  - Cliente de Sack en 26.3: PASS en el arte genérico (apagada, encendida y menú) y en el arte de la 4A.
- 2026-12-02/03: fase 4A (cinco máquinas).
  - Tareas 1–7 en el worktree `rpgroll-utilities-f4` y revisión final de un revisor nuevo (587 pruebas).
  - Banco `utilities-qa-f4`: todo PASS en 26.1.2 con bots y por RCON en 26.3.
  - Cliente de Sack el 2026-12-03: PASS en modelos, menús, caras, progreso y mejoras; Mayús+clic sin ver.
  - En main el 2026-12-03 (14e1d88d, cherry-pick del worktree) y en GitHub; 587 pruebas en main.

- 2026-11-30 a 2026-12-02: fase 3 (recetas y mesas).
  - Tareas 1–7 con subagentes en el worktree `rpgroll-utilities-f3` y revisión final cerrada (465 pruebas).
  - Banco `utilities-qa-f3` (tarea 8): 24 PASS, 1 FAIL de RPGRoll-Recipes (C7) y 4 sin probar.
  - Cliente de Sack el 2026-12-01: hallazgos de `/tp` y del modelo en RPGRoll-Recipes.
  - Arreglo de la distancia y fondos dibujados de los siete menús (469 pruebas); cliente el 2026-12-02, PASS.

- 2026-11-29/30: tarea 12 (banco de la fase 2).
  - Jar de desarrollo con permiso de Sack y banco `utilities-qa` con volúmenes nuevos.
  - QA con bots en 26.1.2-74: 39 comprobaciones pasadas y un fallo (F1).
  - Carga de referencia en 26.1.2 y en 26.3-262, más I3 y el cambio de confianza.
  - Zona de prueba para el cliente de Sack, en 26.3.

- 2026-11-26/27: tarea 13. Se compila el jar de desarrollo y se monta el banco `utilities-qa` en Docker.
  - QA con bots en Paper 26.1.2-74: 108 comprobaciones, 0 fallos del plugin.
  - Carga de 1200 dispositivos con inventario lleno, en 26.1.2 y en 26.3-262.
  - Sack autorizó ViaBackwards/ViaVersion 5.12.3 y WorldEdit 7.4.6 / WorldGuard 7.0.21 para 26.3.

- 2026-11-25: Sack elige el enfoque A (familia nueva en el repo RPGRoll), vender y Sackito, y solo Java
  por ahora. Se escriben el diseño y los ocho documentos.
- 2026-11-25: revisión del constructor y respuestas de Sack:
  - una base de pago (núcleo + energía + materiales);
  - sin duplicar Cantera, elevadores, mochilas ni granjas básicas;
  - publicación por tandas, la primera tras la Fase 4.
