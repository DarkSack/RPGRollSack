# RPGRoll Utilities, fase 5C: enlaces y señales — diseño (2026-12-26)

Aprobado por Sack el 2026-12-26. Parte de `2026-12-25-utilities-fase5-transporte-design.md` y de
`2026-12-26-utilities-fase5b-fluidos-design.md`; lo que aquí no se dice sigue como allí.

## 1. Intención

Las tuberías y los conductos llegan hasta donde se colocan. Una mina a 300 bloques o una granja en el Nether siguen necesitando a alguien que
cargue con las cosas. Con los enlaces, lo que sale allí llega a la fábrica de casa sin tender nada en medio.

Es para quien ya tiene la fábrica montada: por eso lo inalámbrico es de nivel 4 y lo dimensional, de nivel 5. El puente y el cable de
señales son de nivel 2 y sirven dentro de una misma base.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Pasar objetos, líquidos, experiencia y energía de una red a otra en un sentido, eligiendo qué pasa.
- Que enlazar sea un clic en un menú, sin comandos ni códigos que recordar.
- Llevar una señal de redstone a cualquier punto de la fábrica.
- Que ni un corte brusco del servidor pierda o duplique nada, tampoco entre dos mundos.

**No objetivos**
- Cargar chunks. Un enlace con un extremo sin cargar se para (Sack, 2026-12-26). El cargador de chunks es de la fase 9.
- Llevar señales por un enlace o por el conducto universal.
- Devolver la señal del cable a la redstone del juego. Un cable fino no puede emitirla. Podría hacerlo una pieza de bloque entero, como el
  detector industrial; se añade si alguien la pide.
- Enlazar con receptores de otra persona, aunque sea de confianza.
- El indexador de cofres, que es la 5D y tendrá su diseño.
- Bedrock.

**Antiobjetivos** (aunque funcione, sería un fracaso)
- Que un enlace saque cosas de un mundo que el servidor quiere separado, como uno creativo.
- Que dos enlaces cruzados se pasen lo mismo de un lado a otro sin parar.
- Que un enlace parado no diga por qué.
- Que por el menú de un enlace alguien vea dónde tiene otro sus bases.

## 3. Enfoques considerados

**Qué es un enlace** (elegido por Sack el 2026-12-26)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **Paso de un sentido (elegido)** | Las dos redes siguen separadas y el enlace deja cruzar lo que diga su menú | Ida y vuelta piden dos enlaces. Es más código |
| Una sola red | Los dos extremos cuentan como tuberías vecinas | Lo más corto, pero no se elige qué pasa y el puente necesitaría otro mecanismo |
| Con almacén propio | El transmisor guarda y va enviando | Deja objetos a medio camino, que es donde una caída los pierde |

**Con el otro extremo sin cargar** (elegido por Sack el 2026-12-26)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **Se para (elegido)** | Sigue solo cuando los dos vuelven a estar cargados | Una base lejana no envía si no hay nadie en el otro lado |
| Sigue funcionando | El enlace mantiene cargados los chunks de sus extremos | Gasta servidor sin nadie dentro y solo vale para lo que esté en ese chunk |

**Cómo entra en lo que ya hay** (decisión mía)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **El cruce de la válvula, con sentido (elegido)** | El reparto de líquidos ya salta de una red a otra por las válvulas. Se le añade sentido y distancia, y el de objetos aprende a hacer lo mismo |
| Un motor aparte para los enlaces | Repetiría prioridades, turnos, permisos y guardado |

## 4. Las piezas

| Id | Nivel | Qué hace |
|---|---|---|
| `network_bridge` — Puente de red | T2 | Un bloque entre dos redes. Lo que entra por detrás sale por delante |
| `wireless_transmitter` — Transmisor inalámbrico | T4 | Envía lo de su red a los receptores que se elijan |
| `wireless_receiver` — Receptor inalámbrico | T4 | Lo entrega en la suya |
| `dimensional_connector` — Conector dimensional | T5 | Lo mismo entre dos mundos. Hacen falta dos: uno en «enviar» y otro en «recibir» |
| `signal_cable` — Cable de señales | T2 | Lleva una señal de redstone a las piezas que toca |

```
[red de la mina]══Transmisor  · · ·  Receptor══[red de casa]

[red A]══▶Puente▶══[red B]
```

Ninguna gasta energía. El cable de señales gasta el límite de los cables; las demás, el de extractores e insertadores. Se rompen y se
llevan como una máquina, con lo elegido y su energía dentro: un receptor puesto en otro sitio sigue enlazado.

**Qué se une con qué.** Transmisor, receptor, conector y puente se unen a tuberías, a los tres conductos y a cables de energía, y con cada uno
comparten lo que ese lleva. También se unen directamente a una máquina, un tanque o una batería. El transmisor, el receptor y el conector
se unen por las seis caras; el puente, solo por detrás y por delante, y se gira desde su menú.

## 5. Cómo se comportan los enlaces

**Qué pasa.** Cuatro botones: objetos, líquidos, experiencia y energía. Recién puesto pasa todo. Para los objetos hay además nueve marcas
como las del extractor: solo estas, o todas menos estas. Y la señal de redstone de siempre: siempre, solo con señal o solo sin señal.
Todo eso se elige en el que envía y en el puente. El receptor no elige nada.

**A dónde va.** Un destino al otro lado de un enlace es uno más: mismas prioridades, mismos turnos y mismas reglas de caras, filtros y
permisos que si estuviera en la red de al lado. Se pueden encadenar varios enlaces, puentes y válvulas, y pasa lo que dejen todos.
Objetos, líquidos y experiencia llegan al instante, sin tope del enlace: ya lo ponen el extractor y las caras.

**Entre tanques.** La 5B dice que un tanque que da a una red no recibe de otro tanque por ella. A través de un enlace eso solo vale si hay un
camino de vuelta. Así un tanque de la mina llena el de casa, y el de casa alimenta sus máquinas.

**La energía.** Necesita una reserva pequeña en cada extremo, un segundo de lo que pasa:

| Pieza | Pasa por tick | Reserva |
|---|---|---|
| Puente | 500 RE | 10 000 RE |
| Inalámbrico | 10 000 RE | 200 000 RE |
| Dimensional | 50 000 RE | 1 000 000 RE |

El que envía se llena de su red después de las máquinas de allí y antes que las baterías. El que recibe da como un generador. Con varios
receptores se reparte por turnos. Si la energía puede volver por otro enlace al sitio de donde salió, no pasa por ninguno de los que
cierran ese círculo, y su menú lo dice: si no, daría vueltas sin fin entre las baterías.

**Enlazar.** El menú del que envía abre la lista de los receptores de su dueño, con mundo y coordenadas, también los que no están cargados.
Un clic enlaza o suelta. Hasta ocho por transmisor. Los que no valen salen apagados con el motivo: demasiado lejos o mundo no autorizado.
Un receptor puede recibir de varios.

```
┌ Receptores ─────────────────────────────┐
│ ◉ world  120, 64, -310      enlazado     │
│ ○ world  -45, 12, 88        libre        │
│ ◌ world  2100, 70, 900      muy lejos    │
└──────────────────────────────────────────┘
```

Solo el dueño y los administradores ven esa lista y cambian los enlaces. Alguien de confianza que abra el menú ve cuántos hay y si
funcionan, sin coordenadas.

**Hasta dónde.** El inalámbrico, dentro del mismo mundo y hasta 512 bloques. El dimensional, sin distancia, entre los mundos autorizados.
Las dos cosas se ajustan en el `config.yml` de la base. Por defecto están autorizados el mundo principal, su Nether y su End; cualquier otro se
añade a mano. Se comprueba al enlazar y también al enviar: quitar un mundo de la lista corta sus enlaces.

**Por qué está parado.** El menú del que envía, el del puente y el medidor de flujo dicen uno de estos: sin receptores, sin señal, el otro
extremo no está cargado, demasiado lejos, mundo no autorizado, sin permiso, o la energía volvería. Con varios receptores, el motivo de
cada uno sale en la lista. El menú del receptor dice cuántos le envían y cuánto llegó en el último minuto.

**Dueños.** Vale la regla de siempre: el dueño del origen y el del destino tienen que poder usarse entre sí, y cada pieza se une a su red solo
si los dueños pueden usarla. Si un receptor cambia de dueño, el enlace deja de valer salvo que se tengan confianza.

## 6. Cómo se comporta el cable de señales

Se coloca y se une como los demás cables, solo con otros de señales. La red está encendida si alguna de sus piezas recibe redstone del juego:
una palanca, un repetidor, un bloque de redstone o el detector industrial. Encendida, todo lo de Utilities que toca un cable lo cuenta
como señal, si ya mira la redstone: las máquinas con ese botón, extremos, interruptor, válvula, enlaces y puente. No hay límite de distancia ni niveles: encendida o apagada.

La respuesta tarda medio segundo como mucho. Sin menú; el medidor, con un clic, dice si está encendida y desde dónde le llega.

## 7. Que no se pierda ni se duplique

- Objetos, líquidos y experiencia: el origen y el destino se guardan en la misma transacción, como hoy. El enlace no guarda nada de eso. Los
  dos mundos comparten base, y los cofres siguen con sus marcas de la 5A, cada uno con el guardado de su mundo.
- Energía: pasa de la reserva de un extremo a la del otro en una sola transacción.
- Los enlaces se guardan en los datos del que envía, con el identificador del receptor. No hay tabla ni migración nuevas.
- Un receptor que ya no existe no se usa, y se quita de la lista al abrirla.

## 8. Cambios en la base

- `BlockFile`: los tipos `link` (con `role: send`, `receive` o `both`, y `reach: world` o `dimensional`), `bridge` y `signal`.
- El paso de una red a otra gana sentido y saltos a distancia, y lo usan los líquidos y los objetos. `PipeRoutes` hoy no cruza nada.
- `EnergyService`: el puente gasta por detrás y da por delante, y entre dos extremos enlazados se mueve la reserva en cada ciclo.
- La señal de una pieza pregunta también a sus cables de señales, en el único sitio donde ya se pregunta por la redstone.
- Una consulta de los receptores de un dueño, en el hilo de la base de datos.
- `config.yml`: `links.wireless-range: 512` y `links.dimensional-worlds: auto`.
- Medidor, `/rpgu network inspect` y visor de recetas, con las piezas nuevas.

Nada de esto cambia lo que hacen los servidores que no tengan Transport.

## 9. Arte

Con la skill minecraft-models: el transmisor y el receptor, que se distingan de lejos y parados o en marcha; el conector dimensional,
enviando y recibiendo; el puente, con el sentido claro de todos los lados; y el cable de señales, apagado y encendido, distinto de los
otros cuatro. Cuatro menús con fondo dibujado: enlace, lista de receptores, receptor y puente.

## 10. Pruebas

- **Unitarias:** un sentido y no el otro; cada uno de los cuatro botones y el filtro; cadenas de enlaces, puentes y válvulas, y en círculo;
  prioridades y turnos a través de un enlace; tanques con y sin camino de vuelta; energía con varios receptores, en círculo y con la reserva
  llena; distancia, mundo no autorizado, receptor sin cargar, roto, vuelto a poner en otro sitio y con otro dueño; puente girado; señal con
  varias entradas y al partir la red.
- **Banco con bots:** una mina en el Nether con cofre, tanque y generador que surte una fábrica del mundo principal; descargar un extremo a
  mitad y volver; quitar el mundo de la lista en marcha; alguien de confianza que abre el menú y no ve coordenadas; veinte `docker kill`
  contando objetos, mB, puntos y energía en los dos mundos; actualizar desde la 1.0.0 y desde un mundo de la 5B sin perder nada.
- **Rendimiento:** 100 enlaces trabajando y 1 000 cables de señales. El MSPT no sube más de 2 ms sobre el mismo mundo sin ellos. Con todo quieto,
  lo nuestro no pasa de 0,1 ms. Poner o quitar uno, 5 ms.
- **Cliente 26.3:** los modelos de todos los lados y de noche, y los cuatro menús.

## 11. Decisiones

**De Sack (2026-12-26):** paso de un sentido, y se para si el otro extremo no está cargado.

**Mías, que Sack puede cambiar al aprobar:**
1. No gastan energía, como el resto de Transport. Su precio es la receta.
2. El conector dimensional es un solo bloque con un botón para enviar o recibir, en vez de dos piezas.
3. Hasta ocho receptores por transmisor y 512 bloques de alcance.
4. Por defecto, el dimensional solo une el mundo principal, su Nether y su End.
5. Solo se enlaza con receptores propios, y solo el dueño ve sus coordenadas.
6. Dos enlaces de energía cruzados se paran los dos y lo dicen.
7. El cable de señales solo sabe encendido o apagado.

## 12. Tamaño y orden

Es un proyecto, del tamaño de la 5B. Un solo plan:
1. El paso con sentido para líquidos y objetos, con el puente.
2. La energía del puente.
3. Transmisor y receptor, con su lista.
4. Conector dimensional.
5. Cable de señales.
6. Medidor, arte, menús, recetas, banco completo, cliente y documentos.

No se publica ni se despliega: Transport sale a la venta con la 5D, el indexador.

## 13. Lo que se deja al constructor

- Recetas, dentro de `BALANCE.md`. El transmisor y el receptor, con piezas de nivel 4; el conector, con el componente dimensional.
- Nombres de clases y sitio exacto de cada botón.
- Cómo saber si llega redstone a una red larga sin mirar cada pieza en cada pasada.
- Cómo se detecta un círculo de energía sin recorrer las redes en cada ciclo: solo cuando algo cambia.
