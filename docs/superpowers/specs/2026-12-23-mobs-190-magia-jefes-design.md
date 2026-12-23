# Mobs 1.9.0: hechizos de Magic en criaturas y cinco jefes

Segunda entrega de la fase 7 (`2026-12-21-mobs-fase7-jefes-design.md`). Enfoque A elegido por Sack el 2026-12-23.
Estado: **aprobada por Sack el 2026-12-23**.

## Por qué

Los tres jefes piloto funcionan en producción, pero todos pelean con las mismas piezas. Con RPGRoll-Magic instalado, un
servidor ya tiene hechizos en YAML que solo pueden usar los jugadores.

**Lo que se busca:** que quien lleva un servidor pueda dar cualquier hechizo suyo a una criatura con una línea de YAML, y que
haya cinco peleas nuevas que se aprendan de forma distinta.

**Sería un fracaso** si un hechizo llega sin aviso, si alcanza a alguien de fuera de la pelea, si rompe un bloque o ejecuta
un comando, si un jefe se queda a medias sin Magic, o si cambian los hechizos que ya lanzan los jugadores.

## Enfoques

| Enfoque | A favor | En contra |
|---|---|---|
| **A. El hechizo es un ataque más, con su aviso (elegido)** | Sin Magic la pelea sigue completa; sirve para cualquier criatura | Se publican dos módulos |
| B. Los jefes nuevos dependen de los hechizos | Peleas más mágicas | Magic exige el core y Mobs no: a quien solo compra Mobs le faltaría media pelea |
| C. Imitar los hechizos dentro de Mobs | Solo se publica Mobs | Los hechizos del servidor no servirían para criaturas |

## El hechizo como ataque

```yaml
attacks:
  list:
    ice_spear:
      weight: 12
      cooldown: 7s
      range: 5-22
      shape: LINE
      size: 22
      width: 2.4
      warn: 1.1s
      particle: SNOWFLAKE
      animation: ice_spear
      end:
        - {type: CAST_SPELL, spell: ice_spear, from: SELF, power: 1}
```

| Clave | Qué es |
|---|---|
| `spell` | Id del hechizo en `plugins/RPGRoll-Magic/spells/` |
| `from` | `SELF`: sale de la criatura hacia la marca. `AT`: empieza en la marca, para los de área. De fábrica, `SELF` |
| `power` | Multiplica el daño y la cura del hechizo. De fábrica, 1. Se multiplica también por el daño de la fase |

- **El hechizo va a la marca, no al jugador.** El punto se fija al empezar el aviso. Quien se aparta, se libra, igual que
  con los demás ataques.
- Con la forma `MARKS` se lanza una vez por marca.
- El daño lo pone el hechizo: ese ataque no lleva `DAMAGE` en `hit:`, porque Minecraft ignora un segundo golpe inmediato.
- **Sin Magic, o si el hechizo no existe,** el ataque no entra en el sorteo ni puede encadenarse. Se comprueba al elegir,
  así que `/magicadmin reload` se nota al momento.
- `CAST_SPELL` vale también en las `skills:` y los `triggers:` de cualquier criatura. Ahí no hay marca: apunta a donde está
  su objetivo en ese instante, y sin objetivo no hace nada.

## Qué puede hacer un hechizo lanzado por una criatura

| Componente | Lanzado por una criatura |
|---|---|
| `PROJECTILE`, `DAMAGE_*`, `PUSH`, `PULL` | Solo a jugadores en supervivencia o aventura. En un altar, solo a los participantes. Un proyectil atraviesa a los demás seres |
| `APPLY_EFFECT`, `REMOVE_EFFECT`, `HEAL` | Igual. Con `target: self`, a la criatura |
| `DASH`, `LEAP`, `TELEPORT` | Mueven a la criatura. Si sale de la arena, vuelve al centro, como hoy |
| `IGNITE` | Prende a los jugadores alcanzados. Nunca pone fuego en el suelo |
| `PARTICLE`, `SOUND`, `ORBIT`, `DELAY` | Igual que para un jugador |
| `VISUAL` | Se ve si el efecto va en un punto o en el objetivo. Si tiene pasos pegados al lanzador, se omite: RPGRoll-FX solo admite jugadores ahí y saldrían encima de la víctima |
| `BREAK_BLOCK`, `PLACE_BLOCK`, `FREEZE_WATER`, `COMMAND`, `SUMMON`, `MESSAGE` | No hacen nada |

- No hay maná, espera, catalizador, runas ni afinidad. El ritmo lo lleva Mobs. La resistencia mágica del jugador sí cuenta.
- El tiempo de canalización del hechizo se ignora: su papel lo hace el aviso.
- No se lanza `SpellCastEvent`, que es de jugadores: Emotes y las misiones no se enteran.
- Si la criatura muere o se va con un hechizo en el aire, el hechizo se corta.
- **Para los jugadores no cambia nada**, y se comprueba con pruebas escritas antes de tocar el motor.

## Cambios en Magic (1.1.14)

- `MagicAPI.castAs(String hechizo, CreatureCast lanzamiento)`. `CreatureCast` lleva la criatura, el punto al que apunta,
  si empieza en ella o en el punto, la potencia, a qué jugadores puede alcanzar y cómo se les hace el daño.
- El daño lo aplica quien llama. Así Mobs lo marca como daño de habilidad (`ScriptedDamage`) aunque un proyectil llegue más
  tarde. Sin eso, Mobs lo cambiaría por el daño de un golpe normal.
- `SpellCastContext` guarda un `LivingEntity` como lanzador. Los componentes que piden un jugador lo comprueban. Las
  llamadas `cast(…, Player, …)` conservan su firma: las usa Combat.
- `MagicAPI.hasSpell(String)`, para el sorteo y el validador.
- Escuela nueva `void` y tres hechizos:

| Hechizo | Escuela | Qué hace |
|---|---|---|
| `ice_spear` | frost | Proyectil rápido: 16 de daño y Congelado |
| `spectral_wave` | void | Proyectil lento y ancho que atraviesa: 18 de daño |
| `void_rift` | void | Medio segundo de partículas en un punto; luego daño de 20 en radio 3 y un tirón hacia el lanzador |

Son hechizos normales: un servidor puede darlos en un grimorio. De fábrica no están en ninguno, así que ningún jugador los
recibe al actualizar. Los ficheros nuevos se copian solos (`ResourceCopier`); los
que el administrador haya editado no se tocan.

## Los cinco jefes

| | Reina arácnida | Titán glaciar | Caballero espectral | Coloso de piedra | Devorador del vacío |
|---|---|---|---|---|---|
| Dónde | Bosque oscuro y jardín pálido | Picos helados, laderas nevadas y púas de hielo | Llanuras y praderas, **de noche** | Colinas ventosas y picos pedregosos | Tierras altas y medias del End |
| Para quién | Hierro | Diamante | Diamante | Diamante encantado | Netherita |
| Altar: centro / esquinas | Tronco de roble oscuro / lana blanca | Hielo compacto / bloque de nieve | Ladrillo de piedra cincelado / farol de almas | Ladrillo de piedra agrietado / andesita pulida | Ladrillo del End / pilar de púrpura |
| Ofrenda | 4 ojos de araña fermentados | 4 hielos azules | 2 membranas de fantasma | 4 bloques de hierro | 2 caparazones de shulker |
| Vida, uno solo (ajustada en la tarea 14) | 950 | 950 | 850 | 1000 | 1300 |
| Golpe normal | 6 | 9 | 9 | 13 | 13 |
| Radio de la arena | 18 | 20 | 20 | 20 | 22 |
| Usa Magic | No | Sí | Sí | No | Sí |

### Reina arácnida: no dejes que te rodee

| Ataque | Forma | Qué hace |
|---|---|---|
| Picotazo | Cono corto | 12 y veneno |
| Red | Marcas, una por jugador | 8 y casi inmóvil 2 s. Llega a quien esté subido |
| Embestida | Línea | Se lanza y empuja: 14 |
| Puesta | Círculo bajo ella | 3 crías (arañas de cueva), 20 s; tope de 6 |

**Fase 2 (50 %):** pone más seguido y encadena red y embestida. Las telarañas son partículas y un efecto: no pone bloques.

### Titán glaciar: no te quedes quieto

| Ataque | Forma | Qué hace |
|---|---|---|
| Lanza de hielo | Línea | Hechizo `ice_spear` |
| Pisotón | Círculo | 22 y lentitud |
| Ventisca | Cono ancho | 14 y congelación; más probable contra quien está quieto |
| Carámbanos | Marcas y sueltas | 18. Llega a quien esté subido |
| Anillo de escarcha | Anillo | 20: pegado a él no alcanza |

**Fase 2 (50 %):** carámbanos más densos, y la lanza encadena con el pisotón.

En la Sackito Network ya está Jotunn, Titán de Escarcha. Para que no se confundan, este es un coloso de hielo sin rostro, no
un gigante, y su pelea va de moverse. Jotunn no se toca.

### Caballero espectral: un duelo

| Ataque | Forma | Qué hace |
|---|---|---|
| Estocada | Línea estrecha | 22, aviso corto (0,8 s) |
| Molinete | Círculo | 18 |
| Desvanecerse | Círculo tras el objetivo | Aparece a su espalda y corta: 20 |
| Onda espectral | Línea ancha | Hechizo `spectral_wave` |
| Lluvia de espadas | Marcas | 16. Llega a quien esté subido |

**Fase 2 (40 %):** más rápido, con cadenas de dos golpes. Sin invocados: es el jefe para pelear solo.

### Coloso de piedra: lento y enorme

| Ataque | Forma | Qué hace |
|---|---|---|
| Puñetazo | Círculo delante | 30, aviso largo (1,8 s) |
| Terremoto | Anillo | 26 y empuja hacia arriba |
| Pedrada | Marcas y sueltas | 24. Llega a quien esté subido |
| Barrido | Cono | 24 y empuja lejos |

Tiene mucha armadura. **Fase 2 (50 %):** pierde la coraza: menos armadura, más velocidad, y el
terremoto encadena con el puñetazo.

### Devorador del vacío: controla dónde estás

| Ataque | Forma | Qué hace |
|---|---|---|
| Grieta | Marcas | Hechizo `void_rift`. Llega a quien esté subido |
| Tirón | Círculo grande bajo él | Atrae a todos y deja 8 |
| Mordisco | Cono | 28; encadena tras el tirón |
| Rayo | Línea | 26 y oscuridad |
| Intercambio | Círculo bajo el objetivo | Aparece allí: 24. Llega a quien esté subido |

**Fase 2 (50 %) y fase 3 (20 %):** grietas dobles y descansos más cortos. Los tirones van siempre hacia dentro y las
apariciones buscan suelo: ningún ataque suyo echa a nadie al vacío.

Sin Magic, el Titán, el Caballero y el Devorador conservan cuatro ataques propios, y al menos uno llega a quien esté subido.
En el Devorador es el Intercambio, que aparece junto a él.

### Lo común

- Meta de la pelea: 2 a 4 minutos con un jugador y el equipo indicado. Nada mata de un golpe a quien tenga la vida llena y
  ese equipo. Las cifras de arriba son el punto de partida y se ajustan en el banco.
- Botín vanilla por jugador, como los tres primeros. Los materiales propios son de la fase 8.
- Espera tras cobrar: 30 min la Reina, 45 el Titán y el Caballero, 60 el Coloso y el Devorador.
- Todos usan la IA de la 1.8.0 (`when`, `then`, `combo`) y frases en español, como los tres primeros.
- Todo está en YAML. Un jefe nuevo se añade con tres ficheros: criatura, altar y modelo.

## Modelos

Cinco modelos propios en `tools/mobs/jefes.py`, para FreeMinecraftModels, con `idle`, `walk`, `attack`, `death` y una animación
por ataque grande, ajustada a su aviso. Texturas pintadas por código; piedra, hielo y púrpura siguen la paleta de los
bloques vanilla. La Reina tiene ocho patas que se mueven por turnos. Sin FreeMinecraftModels se ven como su criatura base
con equipo y los avisos funcionan igual.

`/altares` ya admite 16 jefes por página: los ocho caben sin tocar el menú ni su fondo.

## Validador

`/mobadmin overhaul validate` añade estos avisos:

- El hechizo no existe, o Magic no está. Lo segundo es información, no un error.
- El hechizo alcanza más que su marca: radio mayor que `size`, o proyectil más ancho que la línea.
- El hechizo usa componentes que una criatura no ejecuta.
- El ataque lleva `CAST_SPELL` y además `DAMAGE` en `hit:`.
- Un jefe que sin Magic se queda sin ningún ataque que llegue a quien esté subido.

## Al actualizar

- Los jefes nuevos aparecen en `/altares` solo si `overhaul.bosses` está encendido. En la Sackito Network lo está.
- Los tres jefes actuales no cambian.
- Mobs 1.9.0 funciona sin Magic y con un Magic anterior a la 1.1.14: los ataques con hechizo no salen y se avisa una vez al
  arrancar. Magic 1.1.14 funciona con cualquier Mobs.
- Lib, FX y Effects no cambian.

## También entra

El aviso largo que Mobs escribe al alejarse de criaturas camufladas (`Hiding.onRemove`): se quitan los bloques del disfraz
sin hacerlo durante la descarga del chunk.

## Piezas

| Pieza | Qué hace |
|---|---|
| Magic: `CreatureCast`, `MagicAPI.castAs`, `hasSpell` | Lanzar por una criatura con sus límites |
| Magic: `SpellCastEngine`, `SpellComponentExecutor`, `SpellCastContext` | Admiten un lanzador que no es jugador |
| Mobs: `integration/MagicBridge` | Única clase que conoce Magic. Dice si un hechizo se puede usar y lo lanza |
| Mobs: `MobActionContext` | Gana el punto marcado, opcional. Las acciones actuales no lo miran |
| Mobs: `AttackRunner`, `AttackPicker` | Pasan la marca a las acciones finales y descartan ataques sin hechizo disponible |
| Mobs: contenido | 5 criaturas, 5 altares, 5 modelos |

`plugin.yml` de Mobs añade `RPGRoll-Magic` a `softdepend`. No crea ningún ciclo de carga.

## Pruebas

- **Magic, unidad:** primero, qué hace cada componente con un jugador, para fijar lo de hoy. Después, con una criatura:
  solo jugadores permitidos, ningún bloque ni comando, corte al morir.
- **Mobs, unidad:** sorteo con y sin hechizo, encadenado hacia un ataque no disponible, la marca que recibe la acción, los
  avisos del validador, y que cada jefe tenga un ataque para quien esté subido incluso sin Magic.
- **Bancos 26.1.2 y 26.3:** cada jefe contra un bot quieto (alcanzado) y uno que se aparta (no); un segundo jugador fuera de
  la arena y un aldeano dentro, que no reciben nada; las tres combinaciones de Magic (nuevo, anterior y sin él); el Devorador
  junto al borde de una isla; coste con tres peleas.
- **Que nada cambie:** Bola de fuego, Meteoro y las armas mágicas de Combat, antes y después; los tres jefes actuales.
- **Cliente 26.3:** los cinco modelos con sus animaciones y los tres hechizos.

Orden: Magic y la lanza del Titán de principio a fin, vista en el cliente. Después, los otros cuatro jefes uno a uno.

## Fuera de la 1.9.0

Los seis jefes restantes y la dificultad de Dungeons en el daño (1.10.0); élites y variantes de fábrica con hechizos, aunque
un servidor ya puede dárselos; efectos de FX pegados a una criatura; materiales y trofeos; editar ataques en el menú.

## Llamadas mías, para revisar

1. Los hechizos van a la marca y se pueden esquivar, también los que en manos de un jugador apuntan solos.
2. Tres hechizos nuevos y la escuela `void` van dentro de Magic, no de Mobs.
3. No se toca RPGRoll-FX: los efectos pegados al lanzador no se ven en criaturas.
4. El Titán glaciar convive con Jotunn, con otro aspecto y otra pelea.
5. El Caballero solo se invoca de noche.
6. La Reina no deja telarañas de verdad.
7. El Devorador es el primero pensado para netherita y con tres fases.
