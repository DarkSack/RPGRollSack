# Carreteras y coches: diseño

Fecha: 2026-12-28 · Pide: Sack («si llegamos a hacer asfaltadoras vamos a tener que hacer asfalto y carreteras y por ende carros y automóviles») ·
Estado: **aprobado entero por Sack el 2026-12-28** (líneas finas, coches en este módulo).

## Qué se busca

Que las máquinas de obra sirvan para algo que se usa todos los días: fabricar asfalto, tender una carretera con la pavimentadora, pintarla y viajar por
ella en coche con más gente, más deprisa y gastando menos que por el campo.

## Qué hay ya

- La pavimentadora pone cualquier bloque macizo de su bodega, a 5 de ancho, y se lleva lo que quita.
- La mezcladora amasa arena, grava, tinte y agua. El agua está fija en el código; con otro líquido hay que ampliarla.
- Utilities ya da crudo: el licuador lo saca del carbón.
- Todos los vehículos tienen un solo asiento. El tope de velocidad es de 20 bloques por segundo; el más rápido hoy va a 8.
- A las ruedas les da igual lo que pisen.

## 1. Asfalto

**Propuesta: usar la losa de roble petrificada del juego, con otra textura y otro nombre.** Es un bloque que en supervivencia no se consigue y que solo
sale con órdenes, así que casi nadie lo echará de menos.

- No cuesta nada al servidor: es un bloque normal, sin entidades ni base de datos. Se rompe con pico, suelta lo suyo, lo entienden WorldEdit y las
  protecciones, y la pavimentadora ya casi sabe ponerlo.
- Viene en media altura y entera, así que las cuestas salen suaves, de medio en medio bloque.
- Un ítem es medio bloque; el entero gasta y devuelve dos.
- Límites: sin el paquete de recursos se ve como roble, y en los mapas del juego sale marrón. Si un servidor ya usa ese bloque, cambiará de aspecto.

Se fabrica de dos formas: a mano, con grava, arena y carbón, poca cantidad; y en la mezcladora con un tambor nuevo, con grava, arena y **crudo**, mucha.

| Otra opción | Por qué no |
|---|---|
| Concreto negro o gris | Gratis y ya funciona, pero no parece asfalto y no tiene media altura |
| Un bloque de Utilities, con entidad | Un kilómetro de carretera de 9 de ancho serían 9.000 entidades |
| Bloques de notas con otra textura | Cambian solos cuando se toca lo de al lado y chocan con ItemsAdder, Oraxen y Nexo |

## 2. Rodar por carretera

- `config.yml` lleva una lista de suelos: cuánto cambian la velocidad y el consumo. De serie: asfalto, concreto y camino de tierra.
- Solo lo notan las ruedas; las orugas van igual por todas partes.
- Las máquinas de hoy **no empeoran** fuera de la carretera: en ella ganan. Los coches sí van bastante más lentos por el campo.

## 3. Líneas

![Boceto](vehiculos/carreteras.png)

**Propuesta: finas (derecha).** Cada raya es una pieza plana, una sola por tramo recto de hasta 16 bloques: un kilómetro con sus tres líneas son unas 190
entidades quietas. Se guardan con el mundo. Al romper el asfalto de debajo, la raya se quita.

- **Pintalíneas:** una máquina pequeña que pinta mientras avanza. En su panel: continua, discontinua o doble, blanca o amarilla.
- **Rodillo de mano:** para flechas, paso de peatones, línea de pare y plazas de aparcamiento, y para borrar.
- Gastan tinte. Piden permiso a las protecciones como cualquier obra.

**Alternativa: de bloque entero (izquierda),** con concreto blanco y amarillo. No hay que programar casi nada, pero se comen un bloque de ancho cada una.

## 4. Coches

| Coche | Asientos | En carretera | En el campo | Bodega |
|---|---|---|---|---|
| Utilitario | 4 | 14 bloques/s | 6 | 18 |
| Deportivo | 2 | 20 | 5 | 9 |
| Camioneta | 2 | 13 | 9 | 45 |
| Furgoneta | 2 | 12 | 6 | 81 |

Para comparar: un jugador corre a 5,6 y un caballo bueno, a 14.

- Son vehículos como los demás: YAML, módulos (motor, batería, ruedas, luces, nitro), panel dibujado, energía o combustible, muelle.
- Módulos nuevos: ruedas de calle, deportivas y todoterreno, y alerón. Pintura: el color de la carrocería se cambia con un tinte.
- **Acompañantes:** suben con clic derecho si el asiento está libre y el dueño los deja (nadie, los de confianza de Utilities o todos; se elige en el panel).
  No conducen ni abren la bodega. Se bajan con Mayús.
- **Bocina:** con la tecla de soltar (Q). A los animales y criaturas los apartan; a los jugadores, ni los empujan ni los dañan.

Van **en este mismo módulo**. Comparten todo el motor, y separarlos obligaría a mantener dos plugins que dependen uno del otro. Si algún día se quiere
vender aparte, son sus YAML y sus modelos.

## Lo que puede salir mal

- **Ir a 20 bloques por segundo.** El vehículo lo mueve el servidor y solo se ha visto fluido a 8. Por eso lo primero es un coche de prueba en el cliente. Si
  a esa velocidad da tirones, el tope baja a la que se vea bien y las cifras de la tabla se ajustan.
- **El acompañante a esa velocidad:** va en un asiento aparte, que hay que mover a la vez que el coche. Se mira en la misma prueba, con un bot al lado.
- **Mundo sin cargar:** ir muy deprisa puede alcanzar el borde de lo cargado. Hoy eso es una pared; tendrá que frenar, no chocar.

## Orden

1. **Prueba:** un coche feo a 20 bloques/s con acompañante, y el asfalto puesto. Se mira en el cliente y se decide el tope.
2. **Asfalto y suelos:** bloque, recetas, tambor de asfalto, pavimentadora con medias alturas, velocidad y consumo.
3. **Coches:** asientos, los cuatro, módulos, pintura, bocina, permisos.
4. **Líneas:** pintalíneas y rodillo.

Cada paso con sus pruebas de bots, apagones, carga y cliente, como hasta ahora, y con todos los menús dibujados.

## Fuera, por ahora

Tráfico sin conductor, semáforos y señales, gasolinera propia (el muelle y las tuberías de Utilities ya llenan), radio, daño por choque, matrículas y
trabajadores que asfalten.

## Lo que decide Sack

1. Si las líneas son finas o de bloque entero.
2. Si los coches van en este módulo o aparte.
3. Si falta o sobra algún coche.
