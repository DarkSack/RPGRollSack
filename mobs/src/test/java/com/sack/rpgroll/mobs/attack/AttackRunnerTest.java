package com.sack.rpgroll.mobs.attack;

import com.sack.rpgroll.mobs.attack.AttackDefinition.Shape;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.core.MobPhase;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.registry.ActionRegistry;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Husk;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AttackRunnerTest {

    private final Map<Object, String> names = new java.util.IdentityHashMap<>();
    private final World world = mock(World.class);
    private final FakeMob<Husk> boss = new FakeMob<>(Husk.class, EntityType.HUSK, world, Map.of("max_health", 100.0));
    private final ActionRegistry actions = new ActionRegistry(mock(Plugin.class));
    /** Lo que ha pasado: {@code acción jugador cantidad}. */
    private final List<String> log = new ArrayList<>();
    private final List<Player> players = new ArrayList<>();
    private final List<long[]> due = new ArrayList<>();
    private final List<Runnable> tasks = new ArrayList<>();
    private long tick;
    private final java.util.Set<String> unusable = new java.util.HashSet<>();
    private double floorY = 64;
    private boolean noFloor;
    private final AttackRunner runner = new AttackRunner(actions, (task, delay) -> {
        tasks.add(task);
        due.add(new long[] {tick + delay});
    }, () -> tick * 50, () -> 0, attack -> !unusable.contains(attack.id()), at -> {
        if (noFloor) {
            return null;
        }
        Location ground = at.clone();
        ground.setY(floorY);
        return ground;
    });
    private final List<Location> marks = new ArrayList<>();
    private final Player ana = player("ana", 3, 0);
    private ActiveMobState state = new ActiveMobState(boss.entity.getUniqueId(), "boss", List.of());

    /** Los atributos del juego salen de un registro que aquí no hay. */
    private org.mockito.MockedStatic<com.sack.rpgroll.mobs.overhaul.variant.VariantApplier> attributes;

    @org.junit.jupiter.api.BeforeEach
    void open() {
        attributes = FakeMob.attributes();
    }

    @org.junit.jupiter.api.AfterEach
    void close() {
        attributes.close();
    }

    AttackRunnerTest() {
        for (String type : List.of("DAMAGE", "START", "END")) {
            actions.register(type, (action, ctx) -> log.add(type + " "
                    + (ctx.target() == null ? "-" : names.get(ctx.target())) + " " + action.param("amount", "")
                    + (ScriptedDamage.active() ? "" : " sin marcar")));
        }
        actions.register("CAST_SPELL", (action, ctx) -> {
            log.add("CAST_SPELL " + action.param("power", ""));
            marks.addAll(ctx.marks());
        });
    }

    private Player player(String name, double x, double z) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getWorld()).thenReturn(world);
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.isValid()).thenReturn(true);
        names.put(player, name);
        players.add(player);
        move(player, x, z);
        return player;
    }

    private void move(Player player, double x, double z) {
        when(player.getLocation()).thenAnswer(call -> new Location(world, x, 64, z));
    }

    private static AttackDefinition attack(String id, Shape shape, boolean atTarget, int marks) {
        return new AttackDefinition(id, 10, 0, 0, 16, shape, atTarget, 4, 2, 90, 2, marks, 24, "?", null, null,
                List.of(new MobAction("START", Map.of())), List.of(new MobAction("DAMAGE", Map.of("amount", "10"))),
                List.of(new MobAction("END", Map.of())));
    }

    private static MobDefinition definition(long every, MobPhase phase, AttackDefinition... attacks) {
        return new MobDefinition("boss", null, null, null, 1, null, null, null, MobModel.defaults("HUSK"), null, null,
                null, null, null, null, phase == null ? null : List.of(phase), null, null, null, null, null,
                new AttackSet(every, List.of(attacks)));
    }

    /** Un paso de la IA cada 10 ticks y las tareas pendientes en su tick. */
    private void run(MobDefinition definition, int ticks) {
        for (int i = 0; i < ticks; i++, tick++) {
            for (int t = 0; t < tasks.size(); t++) {
                if (due.get(t)[0] == tick) {
                    tasks.get(t).run();
                }
            }
            if (tick % 10 == 0) {
                runner.tick(boss.entity, definition, state, ana, () -> players);
            }
        }
    }

    private long count(String what) {
        return log.stream().filter(line -> line.startsWith(what)).count();
    }

    // ------------------------------------------------------------ En el aire


    /** El jefe, volando a esa altura y ya en el aire. */
    private void flying(double y) {
        var flight = new com.sack.rpgroll.mobs.flight.Flight(
                new com.sack.rpgroll.mobs.flight.FlightDefinition(7, 0.5, 600_000, 1000, 6, 4000));
        flight.next(0, 30, 0, false);
        flight.next(1000, 30, 0, false);
        flight.next(2000, 30, 7, false);
        state.flight(flight);
        when(boss.entity.getLocation()).thenAnswer(call -> new Location(world, 0, y, 0));
    }

    @Test
    void onlyAirAttacksWhileFlying() {
        flying(71);
        run(definition(1000, null, attack("ground", Shape.CIRCLE, false, 8),
                attack("air", Shape.CIRCLE, false, 8).stage(AttackDefinition.Where.AIR)), 200);
        assertEquals(java.util.Set.of("air"), java.util.Set.copyOf(state.lastAttacks()));
    }

    @Test
    void neverAirAttacksOnTheGround() {
        run(definition(1000, null, attack("ground", Shape.CIRCLE, false, 8),
                attack("air", Shape.CIRCLE, false, 8).stage(AttackDefinition.Where.AIR)), 200);
        assertEquals(java.util.Set.of("ground"), java.util.Set.copyOf(state.lastAttacks()));
    }

    @Test
    void anyComesFromBoth() {
        MobDefinition any = definition(1000, null, attack("any", Shape.CIRCLE, false, 8)
                .stage(AttackDefinition.Where.ANY));
        run(any, 30);
        assertEquals(1, count("DAMAGE ana"));
        flying(71);
        run(any, 60);
        assertTrue(count("DAMAGE ana") >= 2);
    }

    @Test
    void nothingWhileItTakesOffOrIsStunned() {
        flying(71);
        state.flight().hurt(10);
        run(definition(1000, null, attack("any", Shape.CIRCLE, false, 8).stage(AttackDefinition.Where.ANY)), 100);
        assertEquals(List.of(), log);
    }

    /** Su círculo sale del suelo que tiene debajo, no de donde vuela: si no, no alcanzaría a nadie. */
    @Test
    void fromTheAirItMarksTheGround() {
        flying(71);
        run(definition(60_000, null, attack("a", Shape.CIRCLE, false, 8).stage(AttackDefinition.Where.AIR)), 30);
        assertEquals(1, count("DAMAGE ana"));
    }

    @Test
    void knockedDownMidWarningItDoesNotLand() {
        flying(71);
        MobDefinition air = definition(60_000, null, attack("a", Shape.CIRCLE, false, 8)
                .stage(AttackDefinition.Where.AIR));
        run(air, 10);
        state.flight().hurt(10);
        run(air, 60);
        assertEquals(0, count("DAMAGE"));
        assertFalse(state.attacking());
    }

    // ------------------------------------------------------------ Refugios

    private final List<double[]> drawn = new ArrayList<>();

    private void watchParticles() {
        org.mockito.Mockito.doAnswer(call -> drawn.add(new double[] {call.getArgument(1), call.getArgument(3)}))
                .when(world).spawnParticle(org.mockito.ArgumentMatchers.any(org.bukkit.Particle.class),
                        org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyDouble(),
                        org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyInt(),
                        org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyDouble(),
                        org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyDouble());
    }

    private static AttackDefinition safe(int scatter) {
        return new AttackDefinition("safe", 10, 0, 0, 20, Shape.SAFE, false, 2, 2, 90, 2, 8, 40, "CRIT", null, null,
                List.of(new MobAction("CAST_SPELL", Map.of("power", "1"))),
                List.of(new MobAction("DAMAGE", Map.of("amount", "10"))), List.of()).scatter(scatter);
    }

    @Test
    void safeHurtsWhoIsOutside() {
        Player beto = player("beto", -5, 0);
        run(definition(60_000, null, safe(0)), 1);
        assertEquals(2, marks.size());
        Location refuge = marks.getFirst();
        move(ana, refuge.getX(), refuge.getZ());
        run(definition(60_000, null, safe(0)), 45);
        assertEquals(0, count("DAMAGE ana"));
        assertEquals(1, count("DAMAGE beto"));
        assertTrue(beto.isValid());
    }

    @Test
    void safeOffersOnePerPlayer() {
        player("beto", -5, 0);
        run(definition(60_000, null, safe(3)), 1);
        assertEquals(5, marks.size());
        double fromAna = Math.hypot(marks.get(0).getX() - 3, marks.get(0).getZ());
        double fromBeto = Math.hypot(marks.get(1).getX() + 5, marks.get(1).getZ());
        assertTrue(fromAna >= 4 && fromAna <= 7, "a " + fromAna);
        assertTrue(fromBeto >= 4 && fromBeto <= 7, "a " + fromBeto);
    }

    @Test
    void safeShowsItsRefuges() {
        watchParticles();
        run(definition(60_000, null, safe(0)), 1);
        assertTrue(drawn.stream().anyMatch(p -> Math.hypot(p[0] - marks.getFirst().getX(),
                p[1] - marks.getFirst().getZ()) < 0.01), "columna en el centro");
    }

    @Test
    void noFloorNoRefuge() {
        noFloor = true;
        run(definition(60_000, null, safe(0)), 60);
        assertEquals(List.of(), log);
        assertFalse(state.attacking());
    }

    @Test
    void aRefugeOnAnotherFloorDoesNotCount() {
        floorY = 58;
        run(definition(60_000, null, safe(0)), 60);
        assertEquals(List.of(), log);
    }

    @Test
    void warnsBeforeItHurts() {
        MobDefinition definition = definition(60_000, null, attack("slam", Shape.CIRCLE, false, 8));
        run(definition, 24);
        assertEquals(List.of("START ana  sin marcar"), log);
        run(definition, 1);
        assertEquals(List.of("START ana  sin marcar", "DAMAGE ana 10.0", "END ana "), log);
    }

    /** max-marks 1: a bob no le toca marca, pero cae una de las sueltas. */
    @Test
    void scatteredMarksFallAroundTheTarget() {
        Player bob = player("bob", 3 - Math.sqrt(0.5) * 12, 0);
        AttackRunner rain = new AttackRunner(actions, (task, delay) -> {
            tasks.add(task);
            due.add(new long[] {tick + delay});
        }, () -> tick * 50, () -> 0.5);
        AttackDefinition one = attack("rain", Shape.MARKS, false, 1);
        rain.tick(boss.entity, definition(60_000, null, one), state, ana, () -> players);
        run(definition(60_000, null, one), 30);
        assertEquals(0, count("DAMAGE bob"));
        state = new ActiveMobState(boss.entity.getUniqueId(), "boss", List.of());
        rain.tick(boss.entity, definition(60_000, null, one.scatter(3)), state, ana, () -> players);
        run(definition(60_000, null, one), 30);
        assertEquals(1, count("DAMAGE bob"));
        assertTrue(bob.isValid());
    }

    @Test
    void whoLeavesIsSafe() {
        MobDefinition definition = definition(60_000, null, attack("slam", Shape.CIRCLE, false, 8));
        run(definition, 20);
        move(ana, 5, 0);
        run(definition, 10);
        assertEquals(0, count("DAMAGE"));
        assertEquals(1, count("END"));
    }

    @Test
    void theAreaDoesNotFollow() {
        MobDefinition definition = definition(60_000, null, attack("roots", Shape.CIRCLE, true, 8));
        run(definition, 10);
        move(ana, 9, 0);
        run(definition, 20);
        assertEquals(0, count("DAMAGE"));
    }

    @Test
    void overlappingMarksHitOnce() {
        player("beto", 4, 0);
        run(definition(60_000, null, attack("roots", Shape.MARKS, false, 8)), 30);
        assertEquals(1, count("DAMAGE ana"));
        assertEquals(1, count("DAMAGE beto"));
    }

    @Test
    void marksGoToTheNearestWithinRange() {
        player("beto", 12, 0);
        player("caro", 40, 0);
        run(definition(60_000, null, attack("roots", Shape.MARKS, false, 1)), 30);
        assertEquals(1, count("DAMAGE"));
        assertEquals(1, count("DAMAGE ana"));
    }

    @Test
    void onlyPlayersInSurvival() {
        when(player("beto", 1, 0).getGameMode()).thenReturn(GameMode.CREATIVE);
        when(player("caro", 1, 1).isDead()).thenReturn(true);
        run(definition(60_000, null, attack("slam", Shape.CIRCLE, false, 8)), 30);
        assertEquals(1, count("DAMAGE"));
    }

    @Test
    void oneAtATimeAndItSaysSo() {
        MobDefinition definition = definition(0, null, attack("slam", Shape.CIRCLE, false, 8));
        assertTrue(runner.tick(boss.entity, definition, state, ana, () -> players));
        assertTrue(runner.tick(boss.entity, definition, state, ana, () -> players));
        assertEquals(1, count("START"));
        assertTrue(state.attacking());
    }

    @Test
    void waitsBetweenAttacks() {
        MobDefinition definition = definition(3000, null, attack("slam", Shape.CIRCLE, false, 8));
        run(definition, 84);
        assertEquals(1, count("START"));
        assertFalse(state.attacking());
        run(definition, 10);
        assertEquals(2, count("START"));
    }

    @Test
    void aDeadMobEndsQuietly() {
        MobDefinition definition = definition(0, null, attack("slam", Shape.CIRCLE, false, 8));
        run(definition, 1);
        when(boss.entity.isValid()).thenReturn(false);
        for (Runnable task : List.copyOf(tasks)) {
            task.run();
        }
        assertEquals(1, log.size());
        assertFalse(state.attacking());
    }

    @Test
    void aGoneTargetEndsQuietly() {
        MobDefinition definition = definition(60_000, null, attack("slam", Shape.CIRCLE, false, 8));
        run(definition, 5);
        when(ana.isValid()).thenReturn(false);
        when(ana.getWorld()).thenReturn(mock(World.class));
        run(definition, 30);
        assertEquals(List.of("START ana  sin marcar", "END - "), log);
        assertFalse(state.attacking());
    }

    @Test
    void phaseMultipliesTheDamage() {
        state.setStatMultipliers(Map.of("damage", 1.5));
        run(definition(60_000, null, attack("slam", Shape.CIRCLE, false, 8)), 30);
        assertEquals(1, count("DAMAGE ana 15.0"));
    }

    @Test
    void thePhaseChangesWeightsAndRest() {
        MobPhase phase = new MobPhase("two", 50, null, null, null, null, null, null, 0L, Map.of("slam", 0.0), 0);
        MobDefinition definition = definition(60_000, phase, attack("slam", Shape.CIRCLE, false, 8),
                attack("roots", Shape.CIRCLE, true, 8));
        state.setPhaseIndex(0);
        run(definition, 1);
        assertEquals(List.of("roots"), state.lastAttacks());
        run(definition, 30);
        assertEquals(2, count("START"));
    }

    @Test
    void withoutAttacksItDoesNothing() {
        assertFalse(runner.tick(boss.entity, definition(0, null), state, ana, () -> players));
        assertTrue(tasks.isEmpty());
    }

    // ------------------------------------------------------------ Encadenar

    private static AttackDefinition chained(String id, String then) {
        AttackDefinition a = attack(id, Shape.CIRCLE, false, 8);
        return new AttackDefinition(id, id.equals("slam") ? 10 : 0, 0, 0, 16, a.shape(), false, 4, 2, 90, 2, 8, 24, "?",
                null, null, a.start(), a.hit(), a.end(), Map.of(), then, 0);
    }

    private static MobPhase combo(double chance) {
        return new MobPhase("two", 50, null, null, null, null, null, null, 60_000L, Map.of(), 0, chance, 500);
    }

    @Test
    void comboFollowsWithItsWholeWarning() {
        state.setPhaseIndex(0);
        MobDefinition definition = definition(60_000, combo(1), chained("slam", "roots"), chained("roots", "slam"));
        run(definition, 25);
        assertEquals(1, count("DAMAGE"));
        run(definition, 34);
        assertEquals(1, count("DAMAGE"), "descansa medio segundo y avisa los 24 ticks");
        run(definition, 10);
        assertEquals(2, count("DAMAGE"));
        run(definition, 200);
        assertEquals(2, count("DAMAGE"), "nunca más de dos seguidos");
    }

    @Test
    void noComboWithoutAPhaseThatAsksForIt() {
        MobDefinition definition = definition(60_000, null, chained("slam", "roots"), chained("roots", "slam"));
        run(definition, 200);
        assertEquals(1, count("DAMAGE"));
    }

    /** Un eslabón (peso 0) sigue la cadena; se acaba en el que no encadena con nada. */
    @Test
    void aLinkKeepsTheChainGoing() {
        state.setPhaseIndex(0);
        AttackDefinition slam = chained("slam", "two");
        AttackDefinition two = link("two", "three");
        run(definition(60_000, combo(1), slam, two, link("three", null)), 200);
        assertEquals(3, count("DAMAGE ana"));
        assertEquals(List.of("two", "three"), state.lastAttacks());
    }

    private static AttackDefinition link(String id, String then) {
        AttackDefinition a = attack(id, Shape.CIRCLE, false, 8);
        return new AttackDefinition(id, 0, 0, 0, 20, Shape.CIRCLE, false, 8, 2, 90, 2, 8, 20, "CRIT",
                null, null, a.start(), a.hit(), a.end(), Map.of(), then, 0);
    }

    @Test
    void comboWithSomethingThatDoesNotExist() {
        state.setPhaseIndex(0);
        run(definition(60_000, combo(1), chained("slam", "nada")), 200);
        assertEquals(1, count("DAMAGE"));
    }

    // ------------------------------------------------------------ Hechizos

    private static AttackDefinition spell(String id, Shape shape, boolean atTarget, int scatter, String... power) {
        AttackDefinition a = attack(id, shape, atTarget, 8);
        MobAction cast = new MobAction("CAST_SPELL", power.length == 0 ? Map.of() : Map.of("power", power[0]));
        return new AttackDefinition(id, 10, 0, 0, 16, shape, atTarget, 4, 2, 90, 2, 8, 24, "?", null, null, List.of(),
                List.of(), List.of(cast), a.when(), null, scatter);
    }

    @Test
    void endKnowsWhereItWasMarked() {
        for (Shape shape : List.of(Shape.LINE, Shape.CIRCLE)) {
            marks.clear();
            move(ana, 3, 0);
            state = new ActiveMobState(boss.entity.getUniqueId(), "boss", List.of());
            tick = 0;
            tasks.clear();
            due.clear();
            MobDefinition definition = definition(60_000, null, spell("s", shape, shape == Shape.CIRCLE, 0));
            run(definition, 10);
            move(ana, 9, 9);
            run(definition, 20);
            assertEquals(1, marks.size(), shape.name());
            assertEquals(3, marks.getFirst().getX(), 1e-9, shape.name());
            assertEquals(0, marks.getFirst().getZ(), 1e-9, shape.name());
        }
    }

    @Test
    void everyMarkOnce() {
        player("bob", -3, 0);
        run(definition(60_000, null, spell("s", Shape.MARKS, false, 2)), 30);
        assertEquals(1, count("CAST_SPELL"));
        assertEquals(4, marks.size());
    }

    @Test
    void aSpellItCannotUseIsNeverPicked() {
        unusable.add("s");
        run(definition(0, null, spell("s", Shape.LINE, false, 0)), 200);
        assertEquals(List.of(), log);
        unusable.clear();
        run(definition(0, null, spell("s", Shape.LINE, false, 0)), 40);
        assertTrue(count("CAST_SPELL") > 0, "vuelve en cuanto se puede");
    }

    @Test
    void anUnusableFollowUpIsSkipped() {
        state.setPhaseIndex(0);
        unusable.add("roots");
        run(definition(60_000, combo(1), chained("slam", "roots"), chained("roots", "slam")), 200);
        assertEquals(1, count("DAMAGE"));
    }

    @Test
    void phaseMultipliesTheSpellToo() {
        state.setStatMultipliers(Map.of("damage", 1.5));
        run(definition(60_000, null, spell("s", Shape.LINE, false, 0)), 30);
        state = new ActiveMobState(boss.entity.getUniqueId(), "boss", List.of());
        state.setStatMultipliers(Map.of("damage", 1.5));
        run(definition(60_000, null, spell("s", Shape.LINE, false, 0, "2")), 40);
        assertEquals(List.of("CAST_SPELL 1.5", "CAST_SPELL 3.0"), log);
    }

    // ------------------------------------------------------------ Apuntar, recordar y castigar

    /** Ana anda a 4 bloques por segundo hacia +z mientras el jefe descansa; dónde cae la marca. */
    private Location markWhileWalking(double lead, double perTick) {
        MobDefinition definition = definition(60_000, null, spell("s", Shape.CIRCLE, true, 0).lead(lead));
        state.restUntil(1000);
        for (int i = 0; i <= 20; i++) {
            double z = i * perTick;
            move(ana, 3, z);
            run(definition, 1);
        }
        run(definition, 30);
        return marks.getFirst();
    }

    @Test
    void withoutLeadItAimsWhereSheIs() {
        assertEquals(4, markWhileWalking(0, 0.2).getZ(), 1e-6);
    }

    @Test
    void leadAimsWhereSheWillBe() {
        // 24 ticks de aviso a 4 bloques por segundo son 4,8: a la mitad, 2,4.
        assertEquals(4 + 2.4, markWhileWalking(0.5, 0.2).getZ(), 0.05);
    }

    @Test
    void leadNeverGoesTooFar() {
        assertEquals(4 + Tracker.FARTHEST, markWhileWalking(1, 0.2).getZ(), 0.05);
    }

    @Test
    void aTeleportIsNotSpeed() {
        Tracker tracker = new Tracker();
        for (int i = 0; i <= 5; i++) {
            move(ana, 3, i);
            tracker.look(List.of(ana), i * 250L);
        }
        assertEquals(5 + 2, tracker.ahead(ana, 0.5).getZ(), 1e-6, "andando");
        move(ana, 3, 15); // una perla: 10 bloques de golpe
        tracker.look(List.of(ana), 1500);
        assertEquals(15, tracker.ahead(ana, 0.5).getZ(), 1e-6, "aún no se sabe hacia dónde va");
        move(ana, 3, 14);
        tracker.look(List.of(ana), 1750);
        assertEquals(14 - 2, tracker.ahead(ana, 0.5).getZ(), 1e-6, "y vuelve a aprender desde ahí");
    }

    @Test
    void whatMissesComesLessAndWhatHitsMore() {
        AttackDefinition slam = attack("slam", Shape.CIRCLE, false, 8);
        run(definition(60_000, null, slam), 30);
        assertEquals(1.15, state.learned("slam"), 1e-9);
        for (int i = 0; i < 10; i++) {
            state.learn("slam", false);
        }
        assertEquals(0.35, state.learned("slam"), 1e-9, "tiene un suelo");
        state.restUntil(0);
        long before = count("START");
        run(definition(0, null, slam), 30);
        assertTrue(count("START") > before, "si es el único que tiene, sigue saliendo");
        state.enterPhase(combo(0));
        assertEquals(1, state.learned("slam"), 1e-9, "cambia de fase: borrón y cuenta nueva");
    }

    @Test
    void whatDoesNotHurtIsNotJudged() {
        run(definition(60_000, null, spell("s", Shape.LINE, false, 0)), 30);
        assertEquals(1, state.learned("s"), 1e-9);
    }

    @Test
    void cutsItsRestToPunishHealingButNotAlways() {
        org.bukkit.inventory.PlayerInventory inventory = mock(org.bukkit.inventory.PlayerInventory.class);
        org.bukkit.inventory.ItemStack potion = mock(org.bukkit.inventory.ItemStack.class);
        when(potion.getType()).thenReturn(org.bukkit.Material.POTION);
        when(inventory.getItem(org.mockito.ArgumentMatchers.any(org.bukkit.inventory.EquipmentSlot.class))).thenReturn(potion);
        when(ana.getInventory()).thenReturn(inventory);
        when(ana.getHandRaised()).thenReturn(org.bukkit.inventory.EquipmentSlot.HAND);
        AttackDefinition a = attack("grave", Shape.CIRCLE, true, 8);
        AttackDefinition grave = new AttackDefinition("grave", 10, 0, 0, 16, a.shape(), true, 4, 2, 90, 2, 8, 24, "?",
                null, null, a.start(), a.hit(), a.end(), Map.of("healing", 2.0), null, 0);
        MobDefinition definition = definition(6000, null, grave);
        state.restUntil(6000);
        when(ana.isHandRaised()).thenReturn(true);
        run(definition, 59);
        assertEquals(0, count("START"), "la primera mitad del descanso se respeta");
        run(definition, 10);
        assertEquals(1, count("START"));
        run(definition, 100);
        assertEquals(1, count("START"), "acaba de castigarla");
    }

    @Test
    void knowsWhoKeepsShootingFromAfar() {
        assertEquals(0, state.farSince(true, 1000));
        assertEquals(6000, state.farSince(true, 7000));
        assertEquals(0, state.farSince(false, 8000));
        assertEquals(0, state.farSince(true, 9000));
    }

    @Test
    void punishesWhoStandsStill() {
        AttackDefinition a = attack("still", Shape.LINE, false, 8);
        AttackDefinition punish = new AttackDefinition("still", 10, 0, 0, 16, a.shape(), true, 4, 2, 90, 2, 8, 24, "?",
                null, null, a.start(), a.hit(), a.end(), Map.of("still", 1000.0), null, 0);
        AttackRunner middle = new AttackRunner(actions, (task, delay) -> { }, () -> tick * 50, () -> 0.4);
        MobDefinition definition = definition(0, null, attack("other", Shape.LINE, false, 8), punish);
        state.restUntil(2500);
        for (; !state.attacking(); tick += 10) {
            middle.tick(boss.entity, definition, state, ana, () -> players);
        }
        assertEquals(List.of("still"), state.lastAttacks());
    }

}
