# RPGRoll Utilities, fase 4E: cuatro máquinas de varios bloques — diseño (2026-12-25)

Parte del diseño general `2026-11-25-rpgroll-utilities-design.md`. Lo que aquí no se dice sigue como en él y en los de la 4B, la 4C y
la 4D (`2026-12-24-utilities-fase4d-design.md`).

## 1. Intención

Son las cuatro máquinas que faltan de las 41 del catálogo; después se puede preparar la primera venta (Base + Machines). Hasta ahora
cada máquina ocupa un bloque. Estas se construyen pieza a pieza, ocupan sitio en la base del jugador y sustituyen a una fila entera de
máquinas sueltas.

Son para quien ya tiene la fábrica en marcha y quiere volumen: una máquina grande en vez de dieciséis pequeñas. También alivian al
servidor, porque trabaja un dispositivo y no dieciséis.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Las cuatro máquinas de la sección 5, cada una como archivo de `blocks/`, con receta, modelos, menú dibujado y textos en es, en y
  pt_BR.
- Dos piezas nuestras con las que se montan, que se fabrican y se apilan.
- Saber en cada momento qué falta y dónde, sin leer un manual.
- Que un dueño de servidor pueda cambiar la forma, las piezas y las cifras en el YAML.

**No objetivos**
- Colocar las piezas solas o por planos: espera a RPGRoll-Structures (`structures_blueprints`).
- Los demás multibloques del catálogo (reactores, núcleo energético, invernadero, rituales). Usarán lo mismo en sus fases.
- Formas de tamaño variable, puertos especiales y piezas de cristal.
- Bedrock.

**Antiobjetivos** (aunque funcione, sería un fracaso)
- Que romper una pieza pierda o duplique lo que hay dentro.
- Que salga más metal por mineral que hoy. El tope sigue en 4 por mineral bruto.
- Que un jugador no sepa por qué su máquina no arranca.
- Que una máquina montada pese en el servidor o en el cliente más que las sueltas a las que sustituye.

## 3. Restricciones

- Las de la 4A a la 4D: SQL solo en su hilo, ninguna tarea por dispositivo, `…utilities.api` solo crece, solo la API pública de
  Paper 26.1.1 o posterior.
- El código va en la base; RPGRoll-Utilities-Machines trae archivos, recetas y arte.
- Todo menú lleva su fondo dibujado.
- Desplegar en main y los precios se preguntan.

## 4. Enfoques considerados

**Con qué se montan** (elegido por Sack el 2026-12-25)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| Bloques del juego | Un controlador nuestro y cobre, hierro y cristal alrededor | Todo el coste va en el controlador |
| **Piezas propias (elegido)** | Carcasas nuestras que se fabrican, y un controlador | Hay que guardar y dibujar cada pieza |
| Un solo ítem | Coloca la máquina entera | No se construye nada |

**Cómo se guarda una pieza** (decisión mía)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **Como un cable (elegido)** | Un dispositivo con `plainDrop`, sin inventario, energía ni tick. Colocar, romper, protecciones, pistones, explosiones, WorldEdit y recarga de chunks ya están hechos y probados. Hay redes de miles |
| Solo una marca en el chunk | Menos filas en la base, pero hay que repetir todo lo anterior para un segundo tipo de bloque |

**Qué se ve al montarla** (decisión mía)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **Un modelo grande (elegido)** | Las piezas dejan de dibujarse y sale una sola máquina con su silueta. De 45 entidades se pasa a una |
| Las piezas a la vista | Más simple, pero parece un cubo de cajas y son 45 entidades siempre |

## 5. Las máquinas

### 5.1 Piezas

| Id | Nivel | Para |
|---|---|---|
| `frame_industrial` — Carcasa industrial | T3 | El horno industrial |
| `frame_quantum` — Carcasa cuántica | T4 | Las otras tres |

`type: frame` en su archivo. Portador `BARRIER`, como los cables: deja pasar la luz y el modelo grande puede no ser un cubo. Se rompen de
un golpe, como un cable, y sale un ítem que se apila. Gastan el límite de los cables, no el de máquinas.

### 5.2 Las cuatro

El **controlador** es la máquina: guarda ítems, fluidos, energía, mejoras y la operación en marcha. Va en el suelo, en el centro del
frente, mirando a quien lo coloca; el cuerpo crece por detrás.

| Id | Nivel | Ancho × alto × fondo | Piezas | A la vez | Qué hace |
|---|---|---|---:|---:|---|
| `furnace_industrial` — Horno industrial | T3 | 3 × 3 × 3 | 26 | 32 | Todo lo del horno eléctrico |
| `multiblock_refinery` — Refinería | T4 | 3 × 5 × 3 | 44 | 16 | Crudo → combustible y grafito a la vez; agua → agua destilada |
| `multiblock_processor` — Procesador masivo | T4 | 5 × 3 × 3 | 44 | 16 | Mineral bruto → lingotes, o polvo enriquecido, en un solo paso |
| `multiblock_assembler` — Ensambladora avanzada | T4 | 5 × 2 × 3 | 29 | 8 | Todo lo de la ensambladora, y las dos piezas T4 que hoy solo salen a mano de la mesa cuántica |

«A la vez» son operaciones por tanda sin mejoras. La de paralelo las multiplica por 2, 3 o 4, como hoy. Se hacen las que permita lo que
haya dentro: con menos ítems, una tanda menor. Seis ranuras de entrada, seis de salida y cuatro de mejora, como las demás.

**Horno industrial.** Tiempo y RE por ítem como en el horno eléctrico; hace 32 de una vez.

**Refinería.** Hoy hay que elegir: la refinadora saca todo el combustible, y la centrifugadora, la mitad y grafito. Aquí,
1 000 mB de crudo dan 1 000 mB de combustible y un grafito. También destila agua, para abastecer al procesador: dieciséis minerales
piden 32 000 mB por tanda, el trabajo de unos trece destiladores sueltos.

**Procesador.** Un mineral bruto y 2 000 mB de agua destilada dan tres lingotes y un 50 % de un cuarto: lo mismo que la
enriquecedora seguida del horno. El reloj del menú elige lingotes o polvo enriquecido, que hace falta para las piezas cuánticas.

**Ensambladora.** Las recetas de `assembler` y, además, `core_advanced` y `component_dimensional`, con sus mismos ingredientes y al
menos la RE de la mesa.

**Balance.** Ninguna operación gasta menos RE que las sueltas a las que sustituye. Lo que se gana es sitio, volumen, comodidad y que
cuatro mejoras sirven a dieciséis operaciones. El consumo sin mejoras cabe en la transferencia de su nivel. Una prueba repite la cuenta
del carbón: la cadena con la refinería no puede rendir más RE que con la refinadora.

### 5.3 Su archivo

```yaml
type: multiblock
tier: 4
operations: 16
pattern:            # de abajo arriba; cada capa, del frente al fondo, y cada fila como la ve quien mira el frente
  - ["##C##", "#####", "#####"]
  - ["#####", "#####", "#####"]
pieces: {"#": frame_quantum}
hide-pieces: true   # false: las piezas se siguen viendo y no hay modelo grande
from: [assembler]   # además, las recetas de esas máquinas, con el nombre de esta
```

El resto, como en `type: machine`. `C` es el controlador y tiene que haber uno solo, en la capa de abajo y en la fila del frente. Un
espacio es un hueco que no se mira. Como mucho 7 × 7 × 7. Un patrón mal escrito omite el bloque con su motivo, como los demás. El patrón y las piezas se
aplican al reiniciar, y las máquinas que ya no encajen quedan incompletas sin perder nada.

## 6. Cómo se comporta

**Montar.** Al colocar el controlador, su dueño ve en fantasma lo que falta: una pieza pequeña en cada hueco y, en rojo, donde estorba
otro bloque. Solo lo ve él y dura un minuto o hasta completarla. Un botón del menú, «Plano», lo repite y dice cuántas faltan de
cada una. Al poner la última pieza, la máquina aparece montada, con sonido.

**Cuándo cuenta como montada.** Todas las casillas del patrón tienen la pieza que toca, confirmada en la base, de alguien cuyo dueño
pueda usar el controlador y al revés (la regla de los cables), y ninguna es ya de otra máquina. Una pieza es de una sola.

**Montada, es un solo bloque grande.**
- Clic derecho en cualquier pieza abre su menú.
- Un cable o una máquina pegados a cualquier pieza están pegados a la máquina. Sus seis caras son los seis lados del conjunto, y el
  menú de caras sirve igual.
- Un vecino que toca varias piezas del mismo lado cuenta una vez, y la máquina no recibe más energía por tener más cables.
- Dos máquinas grandes pegadas se pasan cosas igual que dos pequeñas.

**Romper una pieza.** Suelta la pieza, las demás vuelven a verse y la máquina se para en un estado nuevo, «Incompleta». No pierde nada:
ni lo de dentro, ni la energía, ni la operación en marcha, que sigue por donde iba al reponerla. Su menú se abre desde el controlador y
deja sacarlo todo. Incompleta no recibe ni entrega nada.

**Romper el controlador.** Como cualquier máquina: un ítem ligado con todo dentro. Las piezas se quedan.

**Chunks.** Puede ocupar hasta cuatro. Si alguno no está cargado, se para sin desmontarse y sigue al volver. Lo que manda son los
bloques que hay: el enlace entre pieza y controlador se recuerda para no redibujar en cada carga, y se comprueba al cargar.

**Explosiones y WorldEdit.** Lo de siempre: inmunes, o rotura normal si el servidor lo eligió. Lo que quite una pieza la deja incompleta.

**Permisos y límites.** El controlador cuenta como una máquina. Cada pieza pregunta a las protecciones al ponerla y al romperla.

## 7. Cambios en la base

- `BlockFile`: `type: frame` y `type: multiblock`, con sus motivos de rechazo.
- Un servicio de multibloques: qué piezas son de qué controlador, cuándo se comprueba (al activarse o irse una pieza o un controlador,
  nunca en cada tick) y el fantasma.
- `MachineType`: operaciones de base y no trabajar incompleta. Las recetas heredadas con `from`, que sí salen en el recetario.
- `ItemPusher`, los fluidos, la red de energía y el clic: donde hoy se busca «el dispositivo de esta posición», una pieza montada responde
  con su controlador.
- `DeviceState`: `INCOMPLETE`.
- `DeviceDisplays`: no dibujar una pieza montada y un modelo del tamaño del conjunto. El frente mira al jugador: el cliente da media
  vuelta al modelo de un `ItemDisplay`, que en la 4D-2 engañó a los bots.

## 8. Arte

Dos piezas; de cada máquina, el controlador suelto, el conjunto parado y el conjunto en marcha; y cuatro fondos de menú. Cada una con su
silueta: el horno, un bloque macizo con boca de fuego; la refinería, una torre con tuberías; el procesador, una línea con tolva y
rodillos; la ensambladora, una mesa larga con brazos. Con la skill minecraft-models y el estilo de cada nivel. Un modelo de varios
bloques no puede desaparecer al mirar uno de sus extremos.

## 9. Pruebas

- **Unitarias:** patrones buenos y malos; las cuatro orientaciones; montar con las piezas en cualquier orden; dos máquinas que se disputan
  una pieza; quitar cada una de las piezas; vecinos de cada lado sin repetir; tandas con pocos ítems; recetas heredadas; el tope de 4 por
  mineral con la cadena entera; la cuenta del carbón; que todo se pueda fabricar desde cero.
- **Banco con bots:** las cuatro de principio a fin; romper y reponer a mitad de una operación, contando ítems, fluidos y RE; una máquina
  entre cuatro chunks, con uno descargado; dueños distintos con y sin confianza; pistones, explosión y WorldEdit; diez `docker kill`
  montando, rompiendo y trabajando; actualizar desde la 4D-2 sin perder nada.
- **Rendimiento:** 20 máquinas montadas trabajando (unas 740 piezas). El MSPT no sube más de 2 ms sobre el mismo mundo sin ellas, y montar
  una no se nota.
- **Cliente 26.3:** fantasma, montar, los modelos en las cuatro orientaciones y desde todos los lados, de noche, y los menús.

## 10. Servidores ya instalados

Los archivos nuevos se copian solos. La fusión de los ya instalados sigue pendiente antes de la primera venta y no entra aquí.

## 11. Decisiones

**De Sack (2026-12-25):** piezas propias.

**Mías, que Sack puede cambiar al aprobar:**
1. Dos piezas, una por nivel, y no una distinta para cada parte de cada máquina.
2. Al completarse, un modelo grande sustituye a las piezas.
3. Sin puertos: cualquier pieza vale para conectar cables y máquinas.
4. Hacen más de una vez, no más barato ni con más metal por mineral.
5. La refinería da el combustible entero y además grafito.
6. El procesador va del mineral al lingote sin horno, y solo con hierro, oro y cobre.
7. La ensambladora automatiza las dos piezas T4 que hoy se hacen a mano.
8. No hay botón que coloque las piezas solas.
9. Al romper una pieza, la máquina se para y lo guarda todo.

## 12. Tamaño y orden

Un proyecto, un solo plan, en este orden:
1. La estructura (piezas, montar, romper, chunks, vecinos y energía) con el horno industrial, hasta pasar el banco. Es lo arriesgado.
2. Las otras tres, que sobre eso son archivos, recetas y arte.
3. Banco completo, cliente, documentos y cierre.

## 13. Lo que se deja al constructor

- Recetas de fabricación, ticks, RE y capacidades de los depósitos, dentro de `BALANCE.md`. Una receta de carcasa da varias, para que
  montar una T4 cueste horas y no días.
- Nombres de clases, aspecto exacto del fantasma y sitio del botón «Plano».
