# RPGRoll-Vehicles — Historial de cambios

## Sin publicar — 0.1.0

Necesita RPGRoll-Utilities 1.1.0. RPGRoll-Machines no cambia.

- Perforadora ligera (T1): se fabrica, se coloca con un clic y se conduce con W, A, S y D. Hace túneles de dos por dos y lo que pica va a
  su bodega. Cada bloque cuesta energía RE según su dureza.
- Doce máquinas de movimiento de tierras: aplanadora, excavadora hidráulica, miniexcavadora, cargadora frontal, retroexcavadora, motoniveladora,
  compactadora, rodillo vibratorio, zanjadora, dragalina, excavadora de ruedas y excavadora de orugas.
- 78 módulos en 15 ranuras, y casi todos se ven puestos: taladros, hojas, palas, rodillos, brazos, cabezales de brazo, ruedas, orugas, motores,
  baterías, impulsos, refrigeración, almacenes, luces, techo, laterales, chasis y accesorios.
- El brazo trabaja donde mira el piloto y la cabina gira con él. El brazo y su cabezal son dos piezas distintas.
- Luces delanteras y traseras. Alumbran de verdad para quien está cerca, se encienden solas de noche y bajo tierra, y se pueden dejar fijas o
  apagadas desde el panel. Las traseras brillan más al frenar.
- Calor: excavar calienta la máquina. Caliente va más despacio y al llegar a 100 para hasta enfriarse.
- Accesorios: horno de a bordo, filtro de escombro, ponedor de antorchas, soporte vital, visor nocturno, engrasador, placa solar y escáner de
  mineral, que da la dirección pero nunca el sitio exacto.
- El taladro se enciende y se apaga con Espacio o desde el panel, y sigue solo hasta que se apaga o baja el piloto. Marcha atrás no pica.
- Nitro: con el módulo puesto, mantener Ctrl da 1,8 veces la velocidad por 60 RE más por tick.
- Muelle de vehículos: a menos de cuatro bloques, recarga el vehículo parado, vacía su bodega y pasa lo que saca a las máquinas y tuberías
  pegadas a él.
- Panel, bodega y módulos con menús dibujados. Se abren con F o con un clic; un ajuste para girar con la mirada.
- Cada bloque pasa por las protecciones como si lo rompiera el piloto. Nunca se rompen los irrompibles, los que guardan algo, los
  dispositivos de Utilities ni los de `digging.deny`.
- Un corte del servidor no pierde ni duplica minerales: lo picado se apunta en el chunk y en la base, y se cuadra al volver.
- Todas las máquinas y módulos se editan en `vehicles/*.yml` y `modules/*.yml`, y se pueden crear nuevos: ver `YAML.md`.
  `/rpgvehicles reload` los aplica sin reiniciar. Un archivo mal escrito se omite con un aviso que dice qué le pasa.
- `/rpgvehicles` dice dónde están los tuyos. Con `rpgvehicles.admin`: `list <jugador>`, `recover <id>` y `reload`.
