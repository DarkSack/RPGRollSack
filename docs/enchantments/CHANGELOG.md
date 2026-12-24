# RPGRoll-Enchantments — Historial de cambios

Una sección por versión publicada, desde la 1.2.0. Cada una dice qué cambia para quien ya tiene contenido montado.

## 1.2.0 (2026-12-23)

Más nivel, 55 encantamientos nuevos y un YAML mucho más capaz. **Necesita RPGRoll-Lib 1.1.16 o posterior**: actualízala
antes; con una más vieja Enchantments se desactiva y la consola lo dice.

**Al actualizar**

- Tu `config.yml` no se toca. Para llegar a Afilado X, sube `super-enchanter.extra-levels` a 5 y `hard-cap` a 20 (antes 3 y
  10) y ejecuta `/renchant reload`. Un tope propio en `caps` puede pasar de `extra-levels`.
- Tus encantamientos siguen funcionando igual: todo lo nuevo del YAML es opcional.
- Tras reiniciar, ejecuta `/srp publish` si usas SackResourcePack, para que se vean los menús dibujados.

**Nuevo**

- 72 encantamientos de fábrica (55 nuevos), todos en `enchantments/*.yml`: sangrado, ejecución, cadena de rayos, flecha
  buscadora, andanada, último aliento, telequinesis, vínculo... Lifesteal y Filo avanzado llegan a nivel X.
- YAML: fórmulas con el nivel (`2 + {level} * 1.5`), varias habilidades por encantamiento, recargas, retrasos,
  repeticiones, efectos en área, condiciones con `&&`, `||` e `in`, 14 activadores y 32 efectos nuevos. Todo explicado en
  `_reference_full.yml`. Lo mal escrito se avisa en la consola.
- Los 2 menús de `/renchant browser` (la lista y el editor) llevan fondo y botones propios si usas SackResourcePack. A quien
  no tenga el paquete se le ven los de cofre. `menus.pack: ""` en `config.yml` los deja siempre de cofre.
- La lista enseña el nombre y la descripción de cada encantamiento, además del id.

**Arreglado**

- El yunque ya no recorta los niveles por encima del máximo, un libro de nivel bajo no rebaja el ítem, y dos libros o dos
  ítems iguales se combinan.
- El Desencantador daba error al abrirse en servidores sin Vault.
- Las preguntas del editor cierran el menú para que escribas en el chat y lo vuelven a abrir, también al cancelar.
- El clic derecho sobre los conflictos o las condiciones los vacía.
- El id de un encantamiento nuevo solo admite letras sin tilde, números, `_` y `-`: es también el nombre del archivo.
