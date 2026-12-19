# RPGRoll-Traders: cómo retomar el trabajo

Punto de entrada para una sesión nueva. Actualizado el 2026-12-19. Si algo de aquí no cuadra con `git log`, manda git.

## Dónde está

| Fase | Versión | Estado |
|---|---|---|
| 2, comercio | 0.1.0 | Hecha (`docs/traders/QA-fase2.md`) |
| 3, aparición y cuerpos | 0.2.0 | Hecha, en `main` y GitHub (`f2f237da`); banco y cliente bien (`docs/traders/QA-fase3.md`) |
| **4, stock, precios y arbitraje** | 0.3.0 | **Programada (tareas 1 a 9), sin probar en un servidor.** Commits locales en `traders`, sin push |
| 5 a 9 | 0.4 a 1.0 | Solo en la spec (§17) |

No hay jar de venta, ni tienda, ni docs públicas, ni despliegue en producción. La venta está prevista para la 1.0.

## Siguiente paso

Tarea 10 de `docs/superpowers/plans/2026-12-17-traders-fase4-stock-precios.md`: pedir a Sack el OK para el jar de desarrollo
y, con él, probar en el banco. Subir los commits a `github/traders` pide otro OK.

Que exista este archivo no es permiso para compilar ni subir nada.

## Fase 4: lo que se decidió al programar

Además de las decisiones del plan:

- El bloque `stock` de un intercambio sustituye entero al del comerciante y tiene que decir su `scope`.
- El tope de reventa usa siempre `max-discount`, no el descuento de cada jugador: si no, uno con carisma compraría barato para
  que otro revendiera. Revender al mismo comerciante paga como mucho el 54 % del precio base.
- Con `on-cycle: disable` se corta el último intercambio de cada vuelta, el que paga. Cada búsqueda parte de cero, así que
  corregir el YAML y hacer `reload` lo devuelve. Las vueltas cortadas se siguen enseñando.
- La búsqueda no mira los `UNIQUE`, los regalos, el combustible, el dinero que pida una estación de Crafting ni los
  recipientes que devuelve una receta.

Por comprobar en el banco: que las recetas de verdad no den avisos falsos, cuánto tarda en leerlas el hilo principal y la
migración de una base de la 0.2.0 (esquema 2 a 3).

## Documentos

- Diseño: `docs/superpowers/specs/2026-12-13-rpgroll-traders-design.md`. Manda sobre los planes.
- Auditoría de lo que ya había: `docs/superpowers/specs/2026-12-13-traders-auditoria.md`.
- Planes: `docs/superpowers/plans/*traders*`.

## Dónde y cómo trabajar

- Worktree `E:\Dev\scratchpad\rpgroll-traders`, rama `traders`. Nunca en `E:\Dev\RPGRoll` (es `main`).
- Pruebas: `./gradlew :traders:test --offline -q`. El 2026-12-19: 336 del módulo y 4581 de todo el repositorio.
- Jar de desarrollo, con OK: `./gradlew :traders:assemble -Prpgroll.dev=true --offline -q`. Sale en `traders/build/libs/`.
  Se salta la licencia: nunca a producción ni a la tienda.
- Todo en español. Sin subagentes. Sin líneas de atribución en los commits.

**Cada cosa pide su propio OK de Sack:** compilar un jar, push, unir a `main`, jar de venta, tienda, docs, desplegar, y
usar su cliente de Minecraft. Los tests y los commits locales, no.

**Al unir a `main`:** otras sesiones también lo mueven. Comprobar antes que `main` y `github/main` siguen donde se esperaba,
correr toda la suite después de unir, y no encadenar el push tras un `| tail`. Modelo:
`E:\Dev\scratchpad\traders-qa\subir-main.sh` (lleva un commit fijo en `ESP`: cambiarlo).

## Banco de pruebas

`E:\Dev\scratchpad\traders-qa`, contenedores `traders-qa` (Paper 26.1.2) y `traders-qa-maria`. Están parados. Desde Git Bash:

```bash
cd /e/Dev/scratchpad/traders-qa
export NODE_PATH=E:/Dev/SackitoNetwork/e2e/bot/node_modules QUIET=1 SQL=maria
docker start traders-qa-maria; sleep 8
node -e "require('./scripts/lib').start().then(()=>process.exit(0))"
MODO=eco node scripts/qa.js goblin dinero       # fase 2; la moneda activa es Economy
node scripts/qa3.js poner modelo                # fase 3
node -e "require('./scripts/lib').stopClean().then(()=>process.exit(0))"
docker stop traders-qa-maria
```

- La configuración activa es la de MariaDB. Las dos están en `no-usados/config-{maria,sqlite}.yml`; con SQLite, quitar
  `SQL=maria`.
- El jar se copia a `server/plugins/`. Los YAML y `lang/` ya extraídos no se actualizan solos: apartarlos si cambian.
- Las claves están en `rcon.txt`, `maria.txt` y la configuración: no mostrarlas ni subirlas.
- `spark profiler` sube el perfil a una web pública. Para medir, `/tick query`.

**Cliente de Sack (Java 26.3):** banco `E:\Dev\scratchpad\mobs-overhaul-qa`, contenedor `mobs-overhaul-qa263`, en
`127.0.0.1:25733`.

- Los jars de Traders, Economy y Vault están apartados en su `no-usados/traders/`. Copiarlos a `server263/plugins/`
  (Traders, recién compilado) y devolverlos al acabar.
- Escena: `scripts/clientetraders.js`, con `CONT=mobs-overhaul-qa263 RCON_PORT=25734 GAME_PORT=25733`.
- Para que se vean los modelos, servir `paquete/` con `python -m http.server 25790 --bind 127.0.0.1`.

## Trampas ya pagadas

- FreeMinecraftModels tarda unos dos minutos en arrancar: esperar a «Fully initialized!» en el log.
- FreeMinecraftModels esconde la entidad al cliente. Los cuerpos con modelo llevan una caja `Interaction` para los clics.
- Un cuerpo invulnerable no genera evento de daño: el clic izquierdo entra por `PrePlayerAttackEntityEvent`.
- La comprobación «¿está el otro plugin?» no puede vivir en la clase que usa sus tipos: la JVM los carga al verificarla.
- Las escrituras SQL pueden repetirse tras un corte: deben dar el mismo resultado dos veces.
- El fondo de los menús es gris claro: títulos oscuros (`{name}` es el nombre sin colores).

## Sin probar de la fase 3

Comprar y vender con dinero en un cliente real, el color nuevo de los títulos en el cliente, WorldGuard, un maniquí con skin
firmada y varios jugadores a la vez.
