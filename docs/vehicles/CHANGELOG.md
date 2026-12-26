# RPGRoll-Vehicles — Historial de cambios

## Sin publicar — 0.1.0 (V1: la Perforadora ligera)

Necesita RPGRoll-Utilities 1.1.0. RPGRoll-Machines no cambia.

- Perforadora ligera (T1): se fabrica, se coloca con un clic y se conduce con W, A, S y D. Hace túneles de dos por dos y lo que pica va a
  su bodega. Cada bloque cuesta energía RE según su dureza.
- Cuatro ranuras con piezas que se ven: taladro (ligero o industrial), movimiento (ruedas u orugas), impulso (nitro) y almacén (cajón o
  contenedor).
- El taladro se enciende y se apaga con Espacio o desde el panel, y sigue solo hasta que se apaga o baja el piloto. Marcha atrás no pica.
- Nitro: con el módulo puesto, mantener Ctrl da 1,8 veces la velocidad por 60 RE más por tick.
- Muelle de vehículos: a menos de cuatro bloques, recarga el vehículo parado, vacía su bodega y pasa lo que saca a las máquinas y tuberías
  pegadas a él.
- Panel, bodega y módulos con menús dibujados. Se abren con F o con un clic; un ajuste para girar con la mirada.
- Cada bloque pasa por las protecciones como si lo rompiera el piloto. Nunca se rompen los irrompibles, los que guardan algo, los
  dispositivos de Utilities ni los de `digging.deny`.
- Un corte del servidor no pierde ni duplica minerales: lo picado se apunta en el chunk y en la base, y se cuadra al volver.
- Vehículos y módulos se definen en `vehicles/*.yml` y `modules/*.yml`. Un archivo mal escrito se omite con un aviso.
- `/vehiculos` dice dónde están los tuyos. Con `rpgvehicles.admin`: `lista <jugador>` y `recuperar <id>`.
