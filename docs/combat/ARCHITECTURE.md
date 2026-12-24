# RPGRoll Combat — cómo está hecho

Módulo `combat/`. Depende solo de la Lib; Items, Extras, Effects y Guilds son opcionales. No compila contra el
core.

## Recorrido de un ataque

1. `InputListener` recibe el clic. Cancela el golpe vanilla (`PrePlayerAttackEntityEvent`) si el ítem es un arma
   de Combat y avisa al motor. Los clics al aire y a bloques llegan por `PlayerInteractEvent`.
2. `CombatEngine.press` pregunta a `Fighter` si el clic empieza un ataque, se guarda o se ignora.
3. `AttackSelector` elige el ataque según el movimiento; sale `CombatAttackEvent` y se cobra la stamina.
4. Una tarea por tick avanza los `Fighter`. En el impacto, `HitShape` dice qué cajas toca el golpe y
   `TargetPicker`, a quién y en qué orden.
5. Por cada objetivo sale `CombatHitEvent` y se llama a `player.attack(objetivo)` dentro de un `Strike`.
6. `StrikeListener` le cambia a ese ataque vanilla el daño y el empujón.

## Recorrido de un golpe que llega a alguien en guardia

1. `DefenseListener` recibe el daño en LOWEST. Se registra después de `StrikeListener`, así que un golpe de Combat ya
   llega escalado.
2. `DefenseService` mira la esquiva (ticks sin daño) y luego la guardia: `isBlocking`, el ítem en alto, su familia y
   su componente `blocks_attacks`.
3. `GuardCheck` decide sin Bukkit: nada, parada, parry o ruptura, con lo parado y el coste.
4. Sale `CombatGuardEvent`. Parry: se cancela el daño, se aturde al atacante (`Fighter.stagger`) y se abre el
   contraataque. Parada con arma: se resta lo parado. Ruptura: al tick siguiente, recarga del ítem y lentitud.

El escudo lo para vanilla: Combat lee cuánto con el modificador `BLOCKING`, como Items. El arma propia lleva
`blocks_attacks` sin reducciones, para que el cliente la levante y vanilla no pare nada.

La esquiva entra por `PlayerInputEvent`: `Defender` guarda las teclas y detecta el doble toque.

## Piezas

| Nombre del encargo | Clase |
|---|---|
| CombatService, AttackEngine | `engine/CombatEngine`, `engine/Fighter` (tiempos, sin Bukkit) |
| ComboRegistry | `ContentManager<Moveset>` + `config/MovesetParser`, `AttackParser` |
| WeaponRegistry | `weapon/WeaponCatalog`, `WeaponResolver`, `WeaponItems`; recetas y forja, `WeaponRecipes`; modelos, `tools/combat/armas.py` |
| HitDetectionService | `model/HitShape`, `engine/TargetPicker`, `engine/Facing` |
| DamagePipeline | `damage/DamagePipeline`, `engine/Strike`, `listener/StrikeListener` |
| StaminaService | `stamina/StaminaPort` (Extras, propia o ninguna); `stamina/Refund`, lo que se devuelve a la de Extras |
| CombatInputAdapter | `listener/InputListener` |
| CombatEffectService | `integration/HitEffects` |
| DefenseService | `defense/DefenseService`, `GuardCheck` y `Defender` (sin Bukkit), `listener/DefenseListener` |
| ProtectionAdapter | No hace falta: el golpe es vanilla y las protecciones lo cancelan como siempre. Aliados en `integration/Allies` |
| MasteryService | `mastery/MasteryService`, `MasteryTree`, `MasteryStore` |
| AnimationAdapter | No hay: el brazo lo mueve el cliente (§10.3 del diseño) |
| Menús | `gui/`: `Menus` (cómo se abren), `CombatMenu` (lo común), `TreeLayout` (sitio de cada nodo). Los dibuja `tools/combat/menus.py` |
| Ritmo y penetración | `engine/Tempo`, `damage/ArmorPierce`. Se suman por `Stats`, de la Lib |

## Por qué el golpe es `player.attack`

Encantamientos, durabilidad, WorldGuard y los listeners de los demás módulos ya están escritos contra el ataque
vanilla. Tres detalles lo hacen posible:

- **Carga.** El clic del cliente reinicia la carga del arma en el servidor. Durante el impacto, un modificador
  transitorio de `ATTACK_SPEED` la deja al 100 %.
- **Barrido.** El barrido vanilla (`ENTITY_SWEEP_ATTACK`) se cancela mientras hay un `Strike`: el área la pone el
  ataque.
- **Invulnerabilidad.** Antes de cada impacto se pone a 0 la pausa entre golpes del objetivo, salvo que sea la
  protección de reaparecer.

## Orden del daño

1. Daño vanilla: atributo, encantamientos, caída de la maza.
2. Se quita el ×1,5 vanilla de golpear cayendo (`remove-vanilla-critical`).
3. Ataque × arma × carga × espalda × contraataque × mano ocupada × agotamiento × objetivo secundario × PvP o PvE.
   Después, en LOWEST también, la guardia de un arma resta lo que para.
4. Tope `max-hit`, si lo hay.
5. El resto de módulos, como siempre: core (LOW), Items y Enchantments (NORMAL), etc. La armadura, al final.
6. En HIGHEST, `ArmorPierce` devuelve la parte de la armadura que ignora el atacante. Va el último porque un `setDamage`
   posterior recalcularía la armadura entera.

Los pasos 2 a 4 ocurren en LOWEST y **una vez por objetivo e impacto**. Si un encantamiento daña al mismo
objetivo dentro del golpe, ese daño no se multiplica otra vez: no hay ciclos.

Items suma su bono plano en el paso 5. `MeleeHit.scale()` (en la Lib) le dice lo fuerte que es el golpe para que
lo sume en proporción, y `MeleeHit.isExtraTarget()`, que no gaste el arma con los objetivos de más.

Aproximación conocida: vanilla no aplica el ×1,5 al daño de los encantamientos, y el paso 2 divide el total. Un
arma con mucho Filo pierde un poco en el golpe cayendo.

## Añadir contenido

- Familia: un archivo en `combos/`. El formato está en `combos/_LEEME.txt`.
- Arma: un archivo en `weapons/` con `materials`, `items` (ids de RPGRoll-Items) o `item` (arma propia).

Un archivo con errores se salta con un aviso en la consola; los demás cargan.

## Para otros plugins

`com.sack.rpgroll.combat.api`: `CombatAttackEvent` (empieza un ataque), `CombatHitEvent` (va a alcanzar a un
objetivo), `CombatGuardEvent` (una guardia va a parar, hacer un parry o romperse) y `CombatDodgeEvent` (va a
esquivar). Todos se pueden cancelar.
