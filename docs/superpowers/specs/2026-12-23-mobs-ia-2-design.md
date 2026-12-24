# IA de criaturas y jefes, segunda parte (Mobs y Dungeons)

Aprobado por Sack el 2026-12-23: «Si» al diseño resumido en el chat. Encargo: «necesito que mejores la IA de los mobs y
jefes en todos los módulos que tengan, enfócate full en eso, revisa todo lo posible y encárgate de que quede súper pulida».
Continúa `2026-12-22-mobs-ia-design.md`; sus 32 escenarios siguen valiendo.

## Para qué

La base (`mobs/ai`) funciona, pero casi nadie la aprovecha. Leyendo el código del 2026-12-23:

- Ninguna de las 108 variantes escribe `ai-profile`: 51 usan el de su tipo y 57 no tienen cerebro, de ellas unas 24
  hostiles. Las élites pelean igual que las demás.
- Los ocho jefes de altar comparten perfil, van de frente entre ataques y apuntan a donde estabas.
- `ash_colossus` (jefe de `goblin_den`) es un PIGLIN_BRUTE: queda fuera del cerebro, y sus habilidades dañan sin aviso.
- Solo los altares tienen arena. En Dungeons nada retiene a las criaturas de una sala ni a los guardianes de una ruina.
- `MobAITask` acerca a su objetivo a un tirador de `mobs/` que está quieto disparando.

**No es:** más vida o daño, ataques sin aviso, romper bloques ni ver a través de paredes fuera de una arena.

## Caminos posibles

1. **Ampliar el cerebro actual (elegido).** Lo heredan Dungeons, Disasters, Seasons, Crates, Items y Magic.
2. Una IA por módulo: código repetido y conductas distintas.
3. NMS: más control, pero se rompe en cada versión.

## Jefes

- **Puntería (`lead`, de 0 a 1, por ataque).** Apunta a donde estará el objetivo al acabar el aviso, según cómo se mueve;
  como mucho a 4 bloques de donde está. Cambiar de dirección lo esquiva. Sin escribirlo, 0: como hasta ahora.
- **Memoria.** Cada vez que un ataque con daño falla, sale menos (×0,7, mínimo ×0,35); cada vez que acierta, un poco más
  (×1,15, máximo ×1,5). Solo cuentan los que tienen `hit`. Se olvida al cambiar de fase.
- **Castigo a quien se cura.** Si el objetivo come o bebe y hay un ataque listo con `when.healing` mayor que 1, el jefe no
  espera la segunda mitad de su descanso. Una vez cada 8 s como mucho.
- **Situación nueva `kiting`:** el objetivo lleva 6 s a 8 bloques o más.
- **Estilo nuevo `ORBIT`:** se mueve alrededor a `move.circle` bloques, cambia de lado si se atasca, y cada `patience` entra
  a pegar durante `rest`.
- **Un perfil por jefe:**

| Jefe | Perfil | Cómo se mueve |
|---|---|---|
| Caballero espectral | `duelist` | Gira a 4 bloques y entra |
| Reina arácnida | `skirmisher` | Pega y se aparta |
| Señor infernal | `warlord` | Media distancia, 8 bloques |
| Rey de las criptas | `commander` | Más lejos, 9 bloques, y entra poco |
| Titán glaciar, Coloso de piedra | `juggernaut` | No para de avanzar, a por el que tiene cerca |
| Devorador del vacío | `predator` | A por el herido |
| Guardián del bosque | `boss` | Como hasta ahora |

- **`ash_colossus`:** sus dos golpes sin aviso pasan a `attacks:`, con el mismo daño. No cambia de aspecto ni de vida.

## Criaturas

- **Tres formas de llevarlas**, según lo que deje el juego:
  - *Entera*: la de siempre, con objetivos de Paper.
  - *A pie*: piglin, piglin bruto, hoglin y zoglin de `mobs/`. Elige objetivo y camino; no usa objetivos de Paper.
  - *Solo objetivo*: slimes, magma, blaze, ghast, fantasma y vex. Elige a quién atacar y esquiva; el juego los mueve.
  - Warden, breeze, shulker, guardianes, dragón, wither y fauna pacífica siguen solos.
- **Esquivar (`move.dodge`, un tiempo; 0 = no).** Si le apuntan con arco, ballesta o tridente, salta a un lado, con ese
  descanso entre saltos. Nunca hacia un sitio malo.
- **Perfiles nuevos:** `beast` (oso, jabalí), `flyer`, `slime`, `berserk` y `bodyguard`, además de los de jefe.
- **Variantes y élites** eligen perfil. En una élite, `ai-profile` manda sobre el de su variante, salvo en tiradores.

## Dungeons

- **Sala como arena.** Las criaturas de una corrida solo pelean con los vivos de su grupo y saben dónde están, pero
  conservan su forma de pelear: el cobarde huye y el arquero guarda distancia.
- **No salen de la mazmorra.** Con `bounds` bien puestos, la que esté fuera vuelve a la entrada de la sala. Y el juego ya no
  las borra por estar lejos de los jugadores: solo contaba su muerte, así que la oleada se quedaba sin terminar.
- **Guardianes de ruinas.** Su casa es donde aparecen, con radio la diagonal de la ruina más 8 bloques (de 16 a 64).
- Dungeons nuevo con un Mobs anterior sigue funcionando, sin esto.

## Rendimiento

Mismos topes: 40 decisiones por pasada y solo con un jugador cerca. Nada nuevo busca rutas ni traza visión por su cuenta.

## Decisiones mías

- `lead` se queda corto a propósito (de 0,4 a 0,8 en los jefes): se busca que haya que moverse distinto, no acertar siempre.
- Los archivos de `ai/` y los jefes que un servidor ya tiene en disco no se pisan al actualizar: hay que copiar los nuevos.
- La versión se decide al publicar: la 1.9.1 se cierra en otra rama.
