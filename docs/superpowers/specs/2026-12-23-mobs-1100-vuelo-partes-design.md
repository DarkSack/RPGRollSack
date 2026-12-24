# Mobs 1.10.0: jefes que vuelan y jefes por partes

Encargo de Sack: «sigue con la 1.10.0 de mobs» y, entre los enfoques propuestos, «Enfoque B». Cierra el catálogo de catorce
jefes de la fase 7. Parte de la rama `mobs-ia-2` (IA nueva) y se une a main **después** de ella.

## Para qué

Los ocho jefes actuales son una sola criatura que pelea en el suelo. Los seis que faltan piden otra cosa: un dragón que
vuela, una serpiente larga, un gólem con una coraza que se rompe.

**Se busca** que se vean y se peleen distinto a los ocho anteriores, con las mismas reglas justas: todo golpe grande avisa.

**Sería un fracaso** si alguien con solo una espada no puede ganar, si pegarle a la cola no cuenta, si un segmento se queda
suelto en el mundo, si un barrido hace daño una vez por cada segmento, o si los ocho jefes actuales cambian.

**No es:** montar al dragón, romper bloques, mutantes (fase 6) ni materiales propios (fase 8).

## Enfoques

| Enfoque | A favor | En contra |
|---|---|---|
| A. Con el motor de la 1.9 | Poco código nuevo | El dragón no vuela y la serpiente es de una pieza |
| **B. Vuelo y cuerpos por partes (elegido por Sack)** | Más vistoso; las piezas sirven para cualquier jefe en YAML | El motor crece; más difícil de equilibrar |
| C. En dos entregas | Se ven antes los primeros | Dos rondas de pruebas y publicación |

Dentro de B, **no** se usa el dragón de Minecraft: trae su propia IA, rompe bloques y no obedece a los ataques con aviso.
La cabeza es un husk, como los demás jefes, y Mobs lo mueve por el aire.

## Piezas nuevas del motor

Todo se escribe en el YAML del jefe. Un jefe que no use estas claves se comporta igual que hoy.

### Vuelo (`flight:`)

```yaml
flight:
  height: 7            # bloques sobre el suelo; se recorta bajo un techo
  speed: 0.5           # bloques por tick
  air: 10s             # lo más que está arriba seguido
  ground: 14s          # lo menos que está abajo entre vuelos
  knock-down: 6        # % de su vida que, quitado en el aire, lo tira al suelo aturdido
  stunned: 4s
```

- Despega, gira alrededor de la arena, ataca desde arriba y baja a pelear. Pasa abajo más tiempo que arriba.
- Quien lleve arco puede derribarlo antes; quien no, espera como mucho `air`.
- No atraviesa bloques ni sale de la arena. Con menos de 5 bloques libres encima, no despega y pelea en el suelo.
- En el aire las marcas de sus ataques se dibujan en el suelo, donde están los jugadores.
- Cada ataque dice cuándo sale con `while: GROUND`, `AIR` o `ANY`. Sin escribirlo, `GROUND`.

### Partes (`parts:`)

```yaml
parts:
  body:
    model: rpgroll_abyssal_serpent_body
    count: 6
    follow: CHAIN      # CHAIN: van detrás, por donde pasó la cabeza. FIXED: pegadas al cuerpo
    spacing: 1.6
    damage: 0.7        # lo que llega al jefe de cada golpe a esta parte
  crystals:
    model: rpgroll_crystal_golem_crystal
    follow: FIXED
    at: [[0.9, 2.2, 0], [-0.9, 2.2, 0], [0, 2.4, -0.8]]
    health: 60         # con vida propia, se rompe; sin ella, solo pasa el daño
    armor: true        # mientras quede una entera, el jefe recibe un 80 % menos
    respawn: 40s
```

- Cada parte es una criatura quieta y sin IA con su modelo. Se le pega con espada, arco o hechizo como a cualquier otra.
- El golpe pasa al jefe **antes** de que otro plugin lo toque, para que Combat, Items y Magic lo calculen una sola vez.
- Un barrido, una explosión o un hechizo de área cuentan una vez por ataque, por muchas partes que alcancen.
- No sueltan botín ni experiencia, no cuentan para misiones, oleadas ni topes, no se guardan con el mundo y nadie las elige
  como objetivo. Desaparecen con el jefe: al morir, al acabar la pelea, al descargarse el chunk o al apagar el servidor.
- Tope de 12 partes por jefe. El validador avisa si se pasa.

### Acciones y formas

| Pieza | Qué hace | Quién la usa |
|---|---|---|
| Acción `BURROW` | Se hunde con todas sus partes, avanza bajo tierra con un rastro de partículas y sale donde estaba la marca. Bajo tierra no recibe daño; 5 s como mucho | Serpiente |
| Acción `GRAB` | Atrapa a un jugador durante un tiempo con daño repartido; lo suelta antes si el jefe recibe cierto daño. Se libera al morir, salir o acabar la pelea | Mímico |
| Forma `SAFE` | Al revés que las demás: alcanza a toda la arena **menos** los círculos marcados. Aviso mínimo de 2 s | Guardián celestial |
| `phases[].model` | Cambia de modelo al entrar en la fase | Dragón, Gólem |

## Los seis jefes

Cifras de partida; se ajustan en el banco. Meta: de 2 a 4 minutos con un jugador y el equipo indicado, y ningún golpe mata a
quien tenga la vida llena.

| | Mímico ancestral | Serpiente abisal | Guardián celestial | Gólem cristalino | Bestia corrupta | Dragón elemental |
|---|---|---|---|---|---|---|
| Dónde | Junglas | Costas rocosas | Cerezos, de día | Cuevas de espeleotemas | Bosque carmesí | Badlands |
| Para quién | Hierro | Diamante | Diamante | Diamante encantado | Diamante encantado | Netherita |
| Altar: centro / esquinas | Cofre / bloque de musgo | Prismarina oscura / linterna de mar | Cuarzo cincelado / madera de cerezo | Bloque de amatista / espeleotema | Bloque de verruga del Nether / luz de hongo | Magma / terracota roja |
| Ofrenda | 2 manzanas doradas | 1 corazón del mar | 8 polvo de piedra luminosa | 8 fragmentos de amatista | 4 lágrimas de ghast | 4 alientos de dragón |
| Vida, uno solo | 900 | 950 | 850 | 900 | 1050 | 1400 |
| Golpe normal | 7 | 9 | 9 | 13 | 12 | 13 |
| Radio de la arena | 16 | 20 | 20 | 14 | 18 | 24 |
| Pieza nueva | `GRAB` | Cadena y `BURROW` | Vuelo y `SAFE` | Partes que se rompen | Ninguna | Vuelo, cola en cadena y modelo por fase |

**Mímico ancestral: no te acerques a la boca.** Mordisco (cono), Lengua (línea que atrae), Tragar (`GRAB`, 3 s), Lluvia de
monedas (marcas; llega a quien esté subido) y Salto (círculo en el objetivo). Fase 2 (50 %): encadena lengua y tragar. El
altar lleva un cofre: pulsarlo con la ofrenda no lo abre; sin ella avisa de lo que falta y se abre como siempre. Hoy un altar
sin ofrenda anula el clic: `AltarListener` dejará pasar los bloques que guardan cosas.

**Serpiente abisal: lee el suelo.** Mordisco (cono), Coletazo (círculo alrededor), Emerger (`BURROW` y círculo), Escupitajo
(marcas; llega a quien esté subido) y Anillo (anillo). Fase 2 (50 %): emerge dos veces seguidas. Pegarle a la cabeza hace
más daño que al cuerpo.

**Guardián celestial: corre a la luz.** Lanza de luz (línea), Juicio (`SAFE`), Pilares (marcas; llega a quien esté subido),
Aletazo (círculo que empuja) y Picado (del aire al suelo, círculo). Fase 2 (45 %): vuela más seguido y los refugios encogen.

**Gólem cristalino: rompe la coraza.** Puñetazo (círculo delante), Esquirlas (cono), Púas (marcas; llega a quien esté
subido) y Resonancia (anillo). Con los tres cristales rotos queda expuesto hasta que vuelven a crecer. Fase 2 (50 %): modelo
agrietado, sin coraza y más rápido.

**Bestia corrupta: acábala rápido.** Zarpazo (cono), Embestida (línea), Rugido (círculo, lentitud), Pústulas (marcas; llega
a quien esté subido) y Frenesí (tres zarpazos seguidos). Tres fases (70, 40 y 15 %), cada una más rápida y más frágil.

**Dragón elemental: tres peleas en una.** Fase de fuego: aliento (cono) y bolas desde el aire (marcas). Fase de hielo
(66 %): ventisca (cono ancho) y carámbanos. Fase de rayo (33 %): rayos (marcas con muchas sueltas) y descarga (anillo). En
todas: coletazo por detrás y picado. Cada fase cambia de modelo: misma forma, otros colores.

Botín vanilla por jugador, frases en español, espera de 30 min (Mímico), 45 (Serpiente y Guardián) y 60 (los otros tres), y
un perfil de la IA nueva para cada uno. Nada usa Magic: funcionan igual sin él.

## Dificultad: dos fallos del código actual

- **Dungeons corta la vida en 1024**, el tope de Minecraft. Un jefe de 1000 en una dificultad ×2 queda casi igual. Lo que
  no quepa se le quita al daño que recibe, como ya hacen los altares.
- **En los altares, con `overhaul.difficulty` encendido, sube la vida pero no el daño** de los ataques. Subirá también, con
  el mismo factor y sus mismos topes. En la Sackito Network está apagado: ahí no cambia nada.

El daño en Dungeons **ya** sube con la dificultad; no se toca.

## Modelos

Generados en `tools/mobs/jefes_1100.py`, texturas pintadas por código con la paleta de los bloques vanilla: seis cabezas o
cuerpos, cuerpo y cola de la serpiente, cristal del gólem y su versión agrietada, cola del dragón y sus otras dos fases.
Sin FreeMinecraftModels se ve la criatura base con equipo; los avisos, el vuelo y las partes siguen funcionando.

## Piezas de código

| Pieza | Qué hace |
|---|---|
| `flight/` (nueva) | Decide cuándo sube y baja, y mueve a la criatura. La decisión, separada del servidor, para probarla |
| `parts/` (nueva) | Crea, mueve, rompe y retira las partes; pasa los golpes al jefe |
| `AttackRunner`, `AttackArea`, `AttackParser` | `while`, `SAFE` y marcas en el suelo cuando está en el aire |
| `AiService` | Cede el movimiento mientras vuela o está bajo tierra |
| `EncounterService` | Factor de dificultad en el daño; no llama «inalcanzable» a quien vuela |
| `ModelsIntegration` | Cambiar de modelo con la criatura viva |
| Dungeons: `DungeonEngine` | Vida por encima del tope |
| `/mobadmin overhaul validate` | Vuelo sin ataques `AIR`, partes sin modelo o de más, `SAFE` sin sitio para refugiarse |

Topes de coste: las partes se mueven cada 2 ticks, solo con un jugador a menos de 48 bloques, sin buscar rutas.

## Orden y pruebas

1. **Prueba de viabilidad en el banco**, antes de nada: un husk que vuela y seis segmentos que lo siguen, vistos con el
   cliente. Si el movimiento se ve a saltos, se para y se cuenta antes de seguir.
2. Vuelo, partes y acciones, cada una con sus pruebas escritas primero.
3. Piloto: Serpiente y Dragón, los más arriesgados, de principio a fin.
4. Los otros cuatro, uno a uno, y los dos arreglos de dificultad.
5. Banco 26.1.2 y 26.3: cada jefe contra un bot quieto y uno que se aparta; ganar **solo con espada**; un barrido sobre
   cuatro segmentos; parar la pelea, descargar el chunk y reiniciar sin que quede ninguna parte; tres peleas a la vez y su
   coste; los ocho jefes anteriores, sin cambios.
6. Cliente: los seis modelos con sus animaciones.

## Riesgos

- El vuelo de una criatura de suelo puede verse a tirones: por eso va primero la prueba de viabilidad.
- Las cuevas de espeleotemas son estrechas: el altar del Gólem pide menos espacio (radio 14, 5 de alto) y puede costar
  encontrar sitio. Si en el banco casi ningún punto vale, se cambia de bioma.
- El alcance de los ataques mide 3 bloques de alto desde la marca. Los del aire marcan el suelo, no la altura del jefe; si no,
  no alcanzarían a nadie.
- La IA nueva aún no está publicada. Si cambia, hay que volver a unirla en esta rama.

## Decisiones mías, para revisar

- El dragón baja siempre: como mucho 10 s arriba y al menos 14 abajo.
- La Serpiente sale en tierra, junto al mar, no dentro del agua.
- La Bestia no usa piezas nuevas: su gracia es el ritmo.
- `MobAITask`, los ocho jefes y sus archivos no cambian; en un servidor que actualiza solo se copian archivos nuevos.
