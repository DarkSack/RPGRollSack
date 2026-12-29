# QA de RPGRoll Cooking 0.6.0

Perfil y niveles, calidad, especialidades, recetas que se aprenden, desafíos y utensilios que se llevan. Jar de desarrollo. Bancos con
Docker: Paper 26.1.2 (bots) y Paper 26.3 (cliente de Java). Los dos arrancan sobre los mundos de la 0.5.0, sin errores y sin estaciones
bloqueadas. El contenido (platos, recetas, textos) se volvió a crear con el de esta versión.

## Bots (Paper 26.1.2, 2026-12-29)

| Caso | Resultado |
|---|---|
| Un principiante ve la hamburguesa cerrada; al pulsarla sale su receta y no la cantidad | PASS |
| Leer su página la enseña y gasta una; la segunda no se gasta y lo dice | PASS |
| Encargarla, ver la calidad que saldrá y de dónde sale, y recogerla | PASS; sale Común y sin marca |
| Salir, volver y reiniciar el servidor: la receta y la especialidad siguen | PASS |
| Subir de nivel y de maestría cocinando (con niveles baratos para la prueba) | PASS, lo avisa |
| Vitrina, doce desafíos y especialidad con segundo clic | PASS |
| Mortero portátil: tres tandas en el acto y tres usos | PASS |
| Bolsa: guarda comida; no guarda un palo ni otra bolsa | PASS |
| Bolsa con mayúsculas, números, tirar y doble clic | PASS, 64 harinas antes y después |
| Bolsa al salir y volver a entrar | PASS, lo mismo dentro |
| Delantal en el pecho y guantes en la otra mano | PASS |
| Con `locks: false`, las 84 recetas de la 0.5.0 en su estación | PASS, 84 de 84 |

## Cliente de Java 26.3 (2026-12-29)

| Caso | Resultado |
|---|---|
| Perfil, vitrina, especialidad, desafíos, calidad, mortero y bolsa, con su fondo | PASS |
| Receta cerrada: dice cómo se aprende | PASS |
| Delantal puesto, de frente y de espaldas; mortero en la mano | PASS |
| Medallas de los desafíos de calidad sin cumplir | Brillaban como si estuvieran hechas: su ítem de reserva era la estrella del Nether. Corregido; el arreglo no se ha vuelto a mirar en el cliente |

## Sin comprobar

- Pagar el cambio de especialidad con una economía de Vault de verdad: el banco no tiene.
- Guardar en MySQL/MariaDB: solo SQLite.
- Los contenidos ya creados por una versión anterior no reciben `specialty` ni `unlock`: los archivos son del dueño. Para tenerlos hay que
  borrar `foods/` y dejar que se cree otra vez.
