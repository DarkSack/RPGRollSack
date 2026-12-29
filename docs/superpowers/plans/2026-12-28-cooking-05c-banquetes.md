# RPGRoll Cooking 0.5.0, parte C: banquetes

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** la mesa de banquetes y siete banquetes que se ponen en una mesa y reparten una porción por jugador.

**Architecture:** un banquete es un plato servido más: la misma `Interaction` y el mismo ítem en su PDC. El ítem lleva además sus
porciones, las que quedan y quién comió ya. `Feast` es ese estado, `Feasts` lo lee y lo escribe en el ítem, y `ServedService` lo usa.

**Tech Stack:** Java 25, Paper API 26.1.1, JUnit 5, Mockito, Python con Pillow.

**Spec:** `docs/superpowers/specs/2026-12-21-cooking-design.md` (§6, §7.5)

## Global Constraints

- De 6 a 12 porciones, y cada jugador toma una por banquete. La porción se descuenta y se guarda antes de darla.
- Tres jugadores a menos de 8 bloques alargan el efecto un 25 %.
- El modelo cambia al vaciarse: lleno, medio y restos. Todo menú con fondo dibujado: la mesa lleva el suyo.
- Textos en es, en y pt_BR.

## Decisiones [Claude]

1. **No se come de la mano:** el ítem lleva la comida, para saber qué da una porción, pero no el componente que permite consumirla.
2. **Se sirve sin agacharse:** agachado existe para no comerse el plato por error, y aquí no puede pasar.
3. **Se toma aunque no haya hambre**, como una bebida: se viene por la compañía y el efecto.
4. **Uno empezado se puede recoger** y conserva porciones e invitados, pero no vale como ingrediente ni se apila.
5. **Vacío queda la bandeja**, que se recoge.
6. **En creativo** no gasta porción ni apunta al invitado.
7. **El hambre de una porción** es el valor del banquete entero entre sus porciones, con la misma fórmula que un plato.
8. **Porciones:** 8 los de carne, verdura, marisco y aventureros; 6 el de expedición; 10 el festivo; 12 el legendario.

## Review Focus

1. **Recoger el banquete y volver a servirlo** para comer otra vez: no se puede, los invitados van en el ítem.
2. **Dos jugadores a por la última porción** en el mismo tick: una porción, y el otro no recibe nada.
3. **Banquete festivo empezado como ingrediente del legendario:** no cuenta, ni en la estación ni en «puedo hacer».
4. **Otro plugin cancela la comida:** ni gasta porción ni apunta al invitado.
5. **Rompen la mesa a mitad:** cae el banquete con lo que le queda.

### Task 1: Modelo y contenido

- [x] `ContentParserTest`: `kind: feast` con `portions` de 2 a 16; fuera de eso, error; sin `portions`, 8; máximo una por pila.
- [x] `EffortTest`: el hambre de una porción sale del valor partido entre las porciones.
- [x] `ItemKind.FEAST`, `CookItem.portions`, `StationKind.BANQUET`, recetas, efectos y sección en el libro. Commit.

### Task 2: Servir y repartir

- [x] `FeastTest`: descontar, invitados, etapas y empezado.
- [x] `ServedServiceTest`: una por jugador, dos a la última, recoger y volver a servir, cancelada, sin hambre, creativo, bandeja al final,
  tres cerca alargan.
- [x] `ItemMatcherTest`: empezado no es ingrediente. `NutritionServiceTest`: el efecto dura un 25 % más en compañía. Commit.

### Task 3: Arte

- [x] Mesa de banquetes, su fondo de menú, 10 iconos y 7 banquetes en tres etapas, más la bandeja. Láminas miradas. Commit.

### Task 4: Banco

- [x] 26.1.2: cocinar los siete; ocho bots a un banquete a la vez; recoger y servir; reinicio a medias. QA y commit.
