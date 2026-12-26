# RPGRoll Utilities, fase 5B: conductos de fluidos y experiencia — diseño (2026-12-26)

Aprobado por Sack el 2026-12-26. Parte de `2026-12-25-utilities-fase5-transporte-design.md`; lo que aquí no se dice sigue como allí.

## 1. Intención

Hoy una bomba tiene que estar pegada al tanque y el tanque pegado a la máquina. Con los conductos, un líquido llega a toda la fábrica
desde un solo sitio, igual que ya llegan los objetos, y la experiencia va del recolector al encantador sin pasar por el jugador.

Es para quien ya usa las tuberías de la 5A y tiene máquinas con depósito. Sirve también sin Machines, para unir bombas, tanques y
generadores de la base.

## 2. Objetivos, no objetivos y antiobjetivos

**Objetivos**
- Llevar líquidos, experiencia, objetos y energía a distancia, con las mismas caras de entrada y salida de siempre.
- Que varios líquidos compartan red sin que haya que pensar en cuál llega a dónde.
- Que un tanque no se quede con el líquido que no toca.
- Que ni un corte brusco del servidor pierda o duplique líquido o experiencia.

**No objetivos**
- Calderos, fuentes del mundo y esponjas. Del mundo saca la bomba.
- Ver el líquido dentro del conducto.
- Que un conducto dé o quite experiencia a un jugador: eso se hace en el menú del tanque, como hoy.
- Filtros por máquina. La máquina ya sabe qué usa.
- Lo inalámbrico, que es la 5C.
- Bedrock.

**Antiobjetivos** (aunque funcione, sería un fracaso)
- Que dos tanques se pasen el mismo líquido uno a otro sin parar.
- Que una máquina se quede parada con un líquido que no gasta y no se puede quitar.
- Que el conducto universal deje sin sentido a los demás.

## 3. Enfoques considerados

**Varios líquidos en una red** (elegido por Sack el 2026-12-26)

| Enfoque | Cómo es | Qué cuesta |
|---|---|---|
| **Varios a la vez (elegido)** | Cada destino coge el que usa, como con los objetos | Un tanque vacío cogería el primero que llegue: su menú permite fijarle uno |
| Uno por red | El primero que entra manda | Un conducto por líquido, y el universal pierde gracia |

**La experiencia** (propuesto a Sack con las piezas, sin objeción)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **Conducto propio (elegido)** | Por dentro es un líquido más, pero separada nunca acaba en un tanque de agua ni al revés |
| Por el conducto de fluidos | Una pieza menos, pero un tanque sin fijar se la quedaría |

**Cómo entra en lo que ya hay** (decisión mía)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **Una red por clase (elegido)** | Objetos, fluidos, experiencia y energía son cuatro redes con el mismo grafo. Un conducto está en una; el universal, en las cuatro. Cada una reparte como ya lo hace |
| Una sola red con todo mezclado | Habría que preguntar en cada paso qué cabe por cada tramo, y tocar la energía, que ya funciona |

**La válvula** (decisión mía)

| Enfoque | Por qué sí o por qué no |
|---|---|
| **Separa dos redes y las comunica (elegido)** | El reparto la cruza si está abierta, si deja pasar ese líquido y mientras le quede cupo. El resto de la red no se entera |
| Un tramo más con condiciones | El grafo no sabe de condiciones por líquido: habría que rehacerlo por cada uno |

## 4. Las piezas

| Id | Nivel | Qué lleva o hace |
|---|---|---|
| `conduit_fluid` — Conducto de fluidos | T2 | Todos los líquidos menos la experiencia |
| `conduit_xp` — Conducto de experiencia | T2 | Solo experiencia |
| `conduit_universal` — Conducto universal | T3 | Objetos, líquidos, experiencia y energía |
| `valve` — Válvula | T2 | Corta, elige el líquido y limita cuánto pasa. Vale en los dos primeros conductos y en el universal |

Ninguna gasta energía. Las cuatro gastan el límite de los cables, se rompen de un golpe y no guardan líquido.

```
[Bomba de agua]──┐                      ┌──[Lavadora]
                 ╞══ conducto ══válvula══╪──[Extrusora]
[Bomba de lava]──┘                      └──[Tanque]
```

**Qué se une con qué.** El conducto de fluidos y el de experiencia no se unen entre sí. El universal se une a tuberías, a los dos conductos
y a cables de cualquier nivel, y con cada uno comparte solo lo que ese lleva. Su energía es la de un cable de nivel 3: 2 000 RE por tick.
Un interruptor de la 5A solo deja pasar objetos, y una válvula solo líquidos y experiencia: puestos en mitad de una línea universal, lo demás
no los cruza. Su sitio es la rama que va a un tanque o a una máquina; el menú de la válvula lo dice si tiene un universal a cada lado.

**Hacia una máquina.** Cada conducto saca un brazo solo hacia lo que puede usarlo: el de fluidos, a lo que tiene depósito; el de experiencia, a
lo que tiene un depósito que la admite; el universal, a lo que sirva para cualquiera de las cuatro cosas.

## 5. Cómo se comporta

**De dónde sale.** Una cara en salida que toca un conducto saca a su red lo que hoy pasaría al vecino pegado. Sigue el mismo tope por cara y
empuje: 250, 1 000, 4 000, 16 000 y 64 000 mB según el nivel de quien da. Si en esa cara hay un vecino pegado y una red, el vecino va primero.

**A dónde va.** Entre los destinos con una cara en entrada, que lo admiten y tienen sitio:
1. Primero máquinas y generadores. Después, los tanques.
2. Dentro de cada grupo, por turnos.

Nada vuelve a donde salió. Si no cabe en ningún sitio, se queda donde estaba.

**Entre tanques.** Un tanque que también da a esa red no recibe de otro tanque por ella, tampoco a través de una válvula: si no, se lo
pasarían sin parar. Sí recibe de bombas y máquinas. Un tanque que solo recibe se llena de cualquiera.

**Fijar el líquido de un tanque.** Un botón en su menú: «cualquiera» o uno de los de `fluids.yml`; con algo dentro, el primer clic fija ese.
Fijado, no admite otro, ni por conducto, ni pegado, ni con cubos. Si ya tenía otro dentro, lo conserva hasta que salga. Se guarda
con el tanque, también al romperlo y volver a ponerlo. Vale también para dejar un tanque solo para experiencia.

**Que una máquina no se atasque.** Por conducto, a un depósito de entrada vacío solo entra un líquido si alguna receta de esa máquina lo usa
junto con lo que ya tiene dentro, objetos y líquidos. Con una receta elegida solo cuenta esa. Pegada o con cubo sigue como hoy.

**Vaciar un depósito.** Un resto menor que un cubo, o un líquido sin cubo, hoy no se puede quitar de la entrada de una máquina. En el menú de
una máquina, un tanque o un generador, Mayús + clic derecho con el cursor vacío en el depósito avisa, y otro igual antes de cinco segundos
tira todo lo que tiene. La experiencia no se tira: se saca como hoy.

**La válvula.** Se pone como un conducto y se une también directamente a una máquina o a un tanque. Un clic abre su menú, con fondo dibujado:
- **Abierta o cerrada**, el botón grande.
- **Redstone**: siempre, solo con señal o solo sin señal, como las demás piezas.
- **Qué pasa**: cualquiera o un solo líquido.
- **Cuánto**: sin límite, 100, 250, 500, 1 000 o 4 000 mB por segundo, sumando los dos sentidos.
- Lo que pasó en el último minuto, y por qué está parada.

Deja pasar en los dos sentidos. Varias seguidas se suman: pasa lo que permita la más estrecha. Entre un conducto de fluidos y uno de
experiencia no comunica nada, porque cada lado lleva lo suyo.

**El medidor de flujo.** Con un clic en un conducto enseña lo que cuelga de su red: qué líquido tiene cada uno, cuánto dio y recibió en el último
minuto y, si no recibe, por qué: lleno, cara cerrada, no usa lo que hay en la red, fijado a otro o sin permiso. En un universal
enseña también la parte de objetos de la 5A. La energía sigue en el medidor de energía.

**Dueños y chunks.** Las reglas de la 5A: dos piezas se unen si el dueño de cada una puede usar la otra, el dueño del origen y el del destino
también, y lo que está en un chunk sin cargar no participa.

**Cuando no hay nada que hacer.** Quien no consigue sacar nada por conducto espera cada vez más, hasta dos segundos, y vuelve al ritmo normal
en cuanto mueve algo. Pegado a otro sigue como hoy.

## 6. Que no se pierda ni se duplique

Los dos lados están en nuestra base, así que cada movimiento guarda origen y destino en la misma transacción, como hoy entre máquinas
pegadas. Un conducto no guarda nada: romperlo no pierde líquido. El cupo de la válvula y los turnos viven en memoria y empiezan de cero al
reiniciar. No hay tabla ni migración nuevas.

## 7. Cambios en la base

- `BlockFile`: el tipo `conduit`, con qué lleva (`carries: [fluid]`, `[experience]` o las cuatro), y el tipo `valve`.
- Dos redes nuevas con `DeviceGrid`, la de fluidos y la de experiencia. El universal entra además en la de objetos y, como cable, en la de energía.
- El reparto de fluidos, al lado del de objetos y con las mismas reglas de origen, permiso y turnos. Lo común se comparte, no se copia.
- `ItemPusher` / `FluidPusher`: después del vecino pegado, la red de esa cara, con lo que quede del tope.
- `MachineType`: qué líquido admite cuando llega por conducto.
- `OneTankType`: el líquido fijado.
- Los brazos: cada conducto con los suyos, y el universal con los de las cuatro redes.
- El medidor, `/rpgu network inspect` y el visor de recetas, con las piezas nuevas.

Nada de esto cambia lo que hacen los servidores que no tengan Transport, salvo fijar el tanque y vaciar un depósito, que son de la base.

## 8. Arte

Con la skill minecraft-models: los tres conductos (núcleo y seis brazos, cada uno de otro color y reconocible junto a la tubería y al
cable), la válvula abierta y cerrada, y un menú con fondo dibujado para la válvula. El menú del tanque gana una casilla: su fondo se
redibuja.

## 9. Pruebas

- **Unitarias:** qué se une con qué, por cada pareja de piezas; dos líquidos en una red y cada máquina con el suyo; máquinas antes que tanques;
  turnos; el origen nunca es destino; dos tanques que dan y reciben, también con una válvula en medio; tanque fijado, vacío y con otro
  dentro; cada máquina con depósito del catálogo con todos los líquidos en la red, sin atascarse; válvula cerrada, con un líquido, con cupo,
  dos seguidas y en círculo; el tope por cara repartido entre el vecino y la red; dueños con y sin confianza.
- **Banco con bots:** bomba de agua y bomba de lava en una red con cuatro máquinas y un tanque; del recolector de experiencia al encantador
  pasando por un tanque, contando puntos; la misma fábrica entera con conducto universal; veinte `docker kill` contando cada mB y cada punto;
  actualizar desde la base 1.0.0 y desde un mundo de la 5A sin perder nada.
- **Rendimiento:** 1 000 conductos y 100 depósitos trabajando, y lo mismo con universal. El MSPT no sube más de 2 ms sobre el mismo mundo sin
  ellos. Con todo quieto, lo nuestro no pasa de 0,1 ms, medido aparte de lo que cuesta enseñar los modelos. Poner o quitar uno, 5 ms.
- **Cliente 26.3:** los modelos juntos, de todos los lados y de noche; el menú de la válvula y el del tanque.

## 10. Decisiones

**De Sack (2026-12-26):** varios líquidos a la vez en una red.

**Mías, que Sack puede cambiar al aprobar:**
1. El conducto de fluidos no lleva experiencia, y el de experiencia no lleva nada más.
2. El universal es de nivel 3, se une a todas las redes normales y lleva la energía de un cable de nivel 3. Los cables de nivel 4 y 5 siguen
   haciendo falta para lo grande.
3. Las máquinas van antes que los tanques, sin prioridad que ajustar.
4. Un tanque que da a la red no recibe de otro tanque.
5. El clic en la válvula abre su menú, y abrir o cerrar es su botón grande. El interruptor de la 5A sigue sin menú.
6. La válvula no tiene sentido único: para eso están las caras de los tanques.
7. El líquido de un depósito se puede tirar, con dos clics para que no pase sin querer.
8. Sin destellos en los conductos.
9. En mitad de una línea universal, la válvula corta la energía y los objetos: va en las ramas.

## 11. Tamaño y orden

Es un proyecto, más pequeño que la 5A porque no toca los cofres. Un solo plan:
1. Las dos redes y el reparto, con los conductos de fluidos y de experiencia, el tanque fijado y las máquinas sin atascos.
2. La válvula.
3. El universal.
4. Medidor, arte, menús, recetas, banco completo, cliente y documentos.

Como la 5A, no se publica ni se despliega: Transport sale a la venta con la 5C.

## 12. Lo que se deja al constructor

- Recetas de fabricación, dentro de `BALANCE.md`. Los conductos, de cuatro en cuatro, más caros que la tubería; el universal, más caro que
  sus cuatro partes juntas.
- Nombres de clases y sitio exacto de cada botón.
- Cómo se recorren las válvulas sin mirar toda la red en cada envío.
