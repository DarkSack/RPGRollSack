# RPGRoll-Traps 1.2.0: trampas de jugadores

Hasta ahora las trampas solo las ponía un admin. Con la 1.2.0 las pone cada jugador para defender su base: se
craftean (o se dan por comando), se colocan como un bloque, se camuflan y quedan a nombre de quien las puso.

## Qué trae

- **Ítem de trampa.** Cada trampa colocable tiene su ítem, con nombre, descripción y cargas. Los ítems con las mismas
  cargas se apilan.
- **`/trapadmin give <jugador> <trampa> [cantidad]`.** De 1 a 64 unidades; si no caben en el inventario, caen al suelo.
- **Recetas de crafteo.** Cada trampa trae la suya, con materiales de vanilla, y se descubren al entrar al servidor.
- **Dueño y aliados.** El dueño y su equipo o gremio (RPGRoll-Guilds) no la disparan ni reciben su efecto. Los demás
  jugadores la disparan solo si el PvP está activo en ese mundo, y los mobs hostiles también (se puede apagar).
- **Camuflaje.** Agáchate y haz clic derecho sobre tu trampa con un bloque en la mano: la trampa pasa a verse como ese
  bloque. Solo sirven bloques sólidos y enteros, sin datos ni inventario, que no caigan ni ardan (nada de arena, TNT o
  cofres). Sin agacharte, el clic es el de siempre y puedes construir pegado a la trampa.
- **Recoger.** El dueño o un aliado la rompe y recupera el ítem con las cargas que le queden y el bloque de camuflaje.
  Si la rompe otro, se dispara sobre él y no suelta nada. Explosiones y pistones no la mueven.
- **Pinchos para granjas de mobs.** Dañan una vez por segundo a todo lo que esté encima y no empujan. Los de hierro no
  dan experiencia, los de oro hacen que el mob suelte la suya y los de diamante golpean a nombre del dueño
  (experiencia y botín de jugador, con el dueño conectado).
- **Ocho trampas nuevas**, con modelo y textura propios y textos en español, inglés y portugués: cepo, respiradero de
  llamas, runa de escarcha, alarma de cuerda, bobina Tesla y los pinchos de hierro, oro y diamante. La mina también se
  puede colocar y craftear.
- **Más ligero con muchas trampas.** Las trampas se buscan por chunk y los cambios se guardan agrupados en segundo
  plano. Colocar y recoger guardan al instante.
- Una trampa de jugador nunca rompe bloques ni prende fuego al terreno, y las trampas de admin se comportan igual que antes.

## Actualizar desde 1.1.x

**La mina.** Si tu servidor ya tiene `plugins/RPGRoll-Traps/traps/landmine.yml`, el plugin no lo sobrescribe, así que la
mina no se podrá colocar ni craftear. Añade esto al final del archivo o borra el archivo y haz `/trapadmin reload` para
recibir el nuevo:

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
