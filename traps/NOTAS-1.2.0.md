# RPGRoll-Traps 1.2.0: trampas de jugadores

Hasta ahora las trampas solo las ponía un admin. Con la 1.2.0 las pone cada jugador para defender su base: se
craftean (o se dan por comando), se colocan como un bloque, se camuflan y quedan a nombre de quien las puso.

## Qué trae

- **Ítem de trampa.** Cada trampa colocable tiene su ítem, con nombre, descripción y cargas. Los ítems con las mismas
  cargas se apilan.
- **`/trapadmin give <jugador> <trampa> [cantidad]`.** De 1 a 64 unidades; si no caben en el inventario, caen al suelo.
- **Recetas de crafteo.** Cada trampa trae la suya, con materiales de vanilla, y se descubren al entrar al servidor.
- **Dueño y aliados.** El dueño y su equipo o gremio (RPGRoll-Guilds) no la disparan ni reciben su efecto. Los demás
  jugadores la disparan también donde no hay PvP, pero ahí las acciones que hacen daño se saltan a los jugadores (la
  alarma y el brillo siguen funcionando). Los mobs hostiles la disparan (se puede apagar).
- **Camuflaje.** Agáchate y haz clic derecho sobre tu trampa con un bloque en la mano: la trampa pasa a verse como ese
  bloque. Solo sirven bloques sólidos y enteros, sin datos ni inventario, que no caigan ni ardan (nada de arena, TNT o
  cofres), ni el bloque de otra trampa (se rechaza). Sin agacharte, el clic es el de siempre y puedes construir pegado a la trampa.
- **Recoger.** El dueño o un aliado la rompe y recupera el ítem con las cargas que le queden y el bloque de camuflaje.
  Si la rompe otro, se dispara sobre él y no suelta nada. Explosiones y pistones no la mueven.
- **Pinchos para granjas de mobs.** Dañan una vez por segundo a los mobs hostiles y a los
  jugadores que no son el dueño ni sus aliados (con PvP) que estén encima, y no empujan. Los de hierro no dan experiencia, los de oro hacen
  que el mob suelte la suya y los de diamante golpean a nombre del dueño (experiencia y botín de jugador). Con el dueño
  desconectado, los de diamante se comportan como los de oro: experiencia, sin botín de jugador. Las demás trampas con el dueño desconectado dañan sin causante y sin experiencia.
- **Ocho trampas nuevas**, con modelo y textura propios y textos en español, inglés y portugués: cepo, respiradero de
  llamas, runa de escarcha, alarma de cuerda, bobina Tesla y los pinchos de hierro, oro y diamante. La mina también se
  puede colocar y craftear.
- **Más ligero con muchas trampas.** Las trampas se buscan por chunk, el tick periódico salta los chunks sin cargar (solo en las trampas de jugador) y los cambios se guardan agrupados en segundo
  plano. Colocar y recoger guardan al instante.
- Una trampa de jugador nunca rompe bloques ni prende fuego al terreno, y las trampas de admin se comportan igual que antes.

## Actualizar desde 1.1.x

**La mina.** El plugin copia sus archivos de ejemplo solo al arrancar; `/trapadmin reload` no los copia. Si no editaste
`plugins/RPGRoll-Traps/traps/landmine.yml`, se actualiza solo al reiniciar el servidor. Si lo editaste, el plugin no lo toca y
deja la versión nueva en `plugins/RPGRoll-Traps/.rpgroll/actualizaciones/landmine.yml`: compárala con la tuya o pega este
bloque al final de tu archivo, y reinicia. Hasta entonces la mina no se podrá colocar ni craftear. Un servidor con
instalaciones muy antiguas, sin registro de copias, tiene el archivo por editado y también recibe la nueva en esa carpeta.

```yaml
item:
  player-placeable: true
  block: TUFF
  recipe:
    shape:
      - " P "
      - "ITI"
    keys:
      P: STONE_PRESSURE_PLATE
      I: IRON_INGOT
      T: TNT
```

Las demás trampas nuevas se copian solas la primera vez.

**config.yml.** El archivo no se reescribe, pero el plugin usa estos valores si faltan, así que no tienes que hacer
nada. Si quieres cambiarlos, pega el bloque y ajústalo:

```yaml
players:
  max-traps-per-player: 8
  mobs-trigger: true
  explosion-immune: true
  piston-immune: true
  recipes: true

storage:
  save-delay-seconds: 5
```

El permiso `rpgrolltraps.limit.bypass` salta el límite por jugador.

**Pinchos.** Dañan una vez por segundo solo si `engine.tick-interval-ticks` está en `20` (el valor por defecto). Con
otro valor el golpe no cae cada segundo.
