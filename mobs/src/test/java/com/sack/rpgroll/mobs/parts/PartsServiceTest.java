package com.sack.rpgroll.mobs.parts;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.overhaul.FakeMob;
import com.sack.rpgroll.mobs.parts.PartDefinition.Follow;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.plugin.PluginManager;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Una serpiente de cuatro segmentos, o un gólem de dos cristales, y quien les pega. */
class PartsServiceTest {

    private static final PartDefinition BODY = new PartDefinition("body", null, 4, Follow.CHAIN, 1.5, List.of(), 0.7, 0,
            false, 40_000, 1);
    private static final PartDefinition CRYSTALS = new PartDefinition("crystals", null, 2, Follow.FIXED, 1,
            List.of(new Vector(1, 2, 0), new Vector(-1, 2, 0)), 0.5, 60, true, 40_000, 1);

    private final World world = mock(World.class);
    private final FakeMob<Husk> boss = new FakeMob<>(Husk.class, EntityType.HUSK, world,
            Map.of("max_health", 1000.0, "scale", 1.0));
    private final ActiveMobState state = new ActiveMobState(boss.entity.getUniqueId(), "serpent", List.of());
    private final List<ActiveMobState> states = new ArrayList<>(List.of(state));
    private final List<Husk> parts = new ArrayList<>();
    private final List<String> log = new ArrayList<>();
    private final List<Runnable> later = new ArrayList<>();
    private final List<Player> players = new ArrayList<>();
    private final Player ana = player(3);
    private Location at = new Location(world, 0, 64, 0, 0, 0);
    private long now;
    private int tick;
    private final PartsService service = new PartsService(() -> states,
            id -> id.equals(boss.entity.getUniqueId()) ? boss.entity : null, later::add, () -> now, () -> tick,
            (mob, trigger) -> log.add(trigger.name()));
    private MockedStatic<com.sack.rpgroll.mobs.overhaul.variant.VariantApplier> attributes;
    private MockedStatic<Bukkit> bukkit;

    @SuppressWarnings("unchecked")
    PartsServiceTest() {
        when(boss.entity.getLocation()).thenAnswer(call -> at.clone());
        when(world.getPlayers()).thenReturn(players);
        when(world.spawn(any(Location.class), eq(Husk.class), eq(SpawnReason.CUSTOM), any(Consumer.class)))
                .thenAnswer(call -> {
                    Husk part = new FakeMob<>(Husk.class, EntityType.HUSK, world,
                            Map.of("max_health", 20.0, "scale", 1.0)).entity;
                    Location[] where = {call.getArgument(0)};
                    when(part.getEquipment()).thenReturn(mock(EntityEquipment.class));
                    when(part.getLocation()).thenAnswer(ask -> where[0].clone());
                    when(part.teleport(any(Location.class))).thenAnswer(move -> {
                        where[0] = move.getArgument(0);
                        return true;
                    });
                    doAnswer(gone -> when(part.isValid()).thenReturn(false)).when(part).remove();
                    call.<Consumer<Husk>>getArgument(3).accept(part);
                    parts.add(part);
                    return part;
                });
        // Lo que le llega al jefe vuelve a pasar por el oyente, como en el servidor.
        doAnswer(call -> {
            EntityDamageByEntityEvent passed = event(boss.entity, current, DamageCause.ENTITY_ATTACK,
                    call.getArgument(0));
            passed.setDamage(passed.getDamage() * others);
            service.onDamage(passed);
            if (!passed.isCancelled()) {
                service.onArmor(passed);
                log.add("jefe " + Math.round(amount * 100) / 100.0);
            }
            return null;
        }).when(boss.entity).damage(anyDouble(), any(DamageSource.class));
        state.parts(List.of(BODY));
    }

    @BeforeEach
    void open() {
        attributes = FakeMob.attributes();
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
    }

    @AfterEach
    void close() {
        bukkit.close();
        attributes.close();
    }

    private Player player(double x) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getLocation()).thenAnswer(call -> new Location(world, x, 64, 0));
        when(player.getPersistentDataContainer()).thenReturn(mock(org.bukkit.persistence.PersistentDataContainer.class));
        players.add(player);
        return player;
    }

    private Entity current;
    private boolean cancelled;
    private double amount;
    /** Lo que multiplica otro plugin que escuche antes, como el crítico de RPGRoll. */
    private double others = 1;

    private EntityDamageByEntityEvent event(LivingEntity victim, Entity by, DamageCause cause, double damage) {
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getEntity()).thenReturn(victim);
        when(event.getDamager()).thenReturn(by);
        when(event.getCause()).thenReturn(cause);
        when(event.getDamageSource()).thenReturn(mock(DamageSource.class));
        double[] value = {damage};
        amount = damage;
        boolean[] off = {false};
        when(event.isCancelled()).thenAnswer(call -> off[0]);
        when(event.getDamage()).thenAnswer(call -> value[0]);
        doAnswer(call -> amount = value[0] = call.getArgument(0)).when(event).setDamage(anyDouble());
        doAnswer(call -> off[0] = call.getArgument(0)).when(event).setCancelled(anyBoolean());
        return event;
    }

    /** @return true si el golpe a esa criatura se anula */
    private boolean hit(LivingEntity victim, Entity by, double damage) {
        current = by;
        EntityDamageByEntityEvent event = event(victim, by, DamageCause.ENTITY_ATTACK, damage);
        service.onDamage(event);
        return event.isCancelled();
    }

    private void walk(double x, double z) {
        Vector to = new Vector(x, 64, z);
        while (at.toVector().distance(to) > 0.01) {
            Vector step = to.clone().subtract(at.toVector());
            at.add(step.multiply(Math.min(1, 0.4 / step.length())));
            service.run();
        }
    }

    private void golem() {
        state.parts(List.of(CRYSTALS));
        service.run();
    }

    @Test
    void theyFollowInAChain() {
        service.run();
        assertEquals(4, parts.size());
        walk(10, 0);
        for (int i = 0; i < 4; i++) {
            assertEquals(10 - 1.5 * (i + 1), parts.get(i).getLocation().getX(), 0.3);
        }
        assertEquals(4, parts.size(), "las mismas, no otras");
    }

    @Test
    void fixedOnesTurnWithTheBody() {
        when(boss.entity.getBodyYaw()).thenReturn(90f); // mira hacia -x
        golem();
        assertEquals(0, new Vector(0, 66, 1).distance(parts.get(0).getLocation().toVector()), 0.01);
        assertEquals(0, new Vector(0, 66, -1).distance(parts.get(1).getLocation().toVector()), 0.01);
    }

    @Test
    void aHitGoesToTheBossWithItsShare() {
        service.run();
        assertTrue(hit(parts.get(2), ana, 10), "la parte no lo recibe");
        assertEquals(List.of("jefe 7.0"), log);
    }

    /** El crítico ya se tiró en la parte: no se vuelve a tirar en el jefe. */
    @Test
    void whatOtherPluginsAddCountsOnce() {
        service.run();
        others = 1.5;
        hit(parts.get(2), ana, 15);
        assertEquals(List.of("jefe 10.5"), log);
    }

    @Test
    void anArrowTooAndPiercingOnlyOnce() {
        service.run();
        Arrow arrow = mock(Arrow.class);
        when(arrow.getUniqueId()).thenReturn(UUID.randomUUID());
        when(arrow.getShooter()).thenReturn(ana);
        hit(parts.get(0), arrow, 10);
        hit(parts.get(1), arrow, 10);
        assertEquals(List.of("jefe 7.0"), log);
    }

    /** Un barrido alcanza a cuatro partes y a la cabeza: es un golpe. */
    @Test
    void oneSweepCountsOnce() {
        service.run();
        for (Husk part : parts) {
            assertTrue(hit(part, ana, 10));
        }
        assertTrue(hit(boss.entity, ana, 1), "tampoco otra vez en la cabeza");
        assertEquals(List.of("jefe 7.0"), log);
        tick++;
        assertFalse(hit(boss.entity, ana, 10));
    }

    @Test
    void twoPlayersOnTheSamePartBothCount() {
        service.run();
        hit(parts.get(0), ana, 10);
        hit(parts.get(0), player(4), 10);
        assertEquals(List.of("jefe 7.0", "jefe 7.0"), log);
        org.mockito.Mockito.verify(boss.entity, org.mockito.Mockito.times(2)).setNoDamageTicks(0);
    }

    @Test
    void itsOwnBlowsAndTheWorldDoNotHurt() {
        service.run();
        assertTrue(hit(parts.get(0), boss.entity, 10));
        assertTrue(hit(parts.get(0), parts.get(1), 10));
        EntityDamageEvent lava = mock(EntityDamageEvent.class);
        when(lava.getEntity()).thenReturn(parts.get(0));
        when(lava.getCause()).thenReturn(DamageCause.LAVA);
        doAnswer(call -> cancelled = call.getArgument(0)).when(lava).setCancelled(anyBoolean());
        cancelled = false;
        service.onDamage(lava);
        assertTrue(cancelled);
        assertEquals(List.of(), log);
    }

    @Test
    void theCoatHoldsUntilItBreaks() {
        golem();
        hit(boss.entity, ana, 10);
        service.onArmor(event(boss.entity, ana, DamageCause.ENTITY_ATTACK, 10));
        assertEquals(2, amount, 1e-9);

        tick++;
        hit(parts.get(0), ana, 60);
        tick++;
        hit(parts.get(1), ana, 60);
        assertEquals(List.of("PART_BROKEN", "jefe 6.0", "PART_BROKEN", "EXPOSED", "jefe 30.0"), log);
        later.forEach(Runnable::run);
        assertEquals(0, service.count());
        service.run();
        assertEquals(0, service.count(), "siguen rotas");

        now = 40_000;
        service.run();
        assertEquals(2, service.count());
        service.onArmor(event(boss.entity, ana, DamageCause.ENTITY_ATTACK, 10));
        assertEquals(2, amount, 1e-9);
    }

    @Test
    void aPhaseCanTakeThemAway() {
        golem();
        state.shed().add("crystals");
        service.run();
        assertEquals(0, service.count());
        service.onArmor(event(boss.entity, ana, DamageCause.ENTITY_ATTACK, 10));
        assertEquals(10, amount, 1e-9);
    }

    @Test
    void theyLeaveWithTheBoss() {
        service.run();
        EntityDeathEvent death = mock(EntityDeathEvent.class);
        when(death.getEntity()).thenReturn(boss.entity);
        service.onDeath(death);
        assertEquals(0, service.count());
        assertTrue(parts.stream().noneMatch(Entity::isValid));
    }

    /** Acaba la pelea, se descarga su chunk o se apaga el servidor. */
    @Test
    void theyLeaveWhenItIsGone() {
        service.run();
        states.clear();
        service.run();
        assertEquals(0, service.count());

        states.add(state);
        service.run();
        assertEquals(4, service.count());
        when(boss.entity.isValid()).thenReturn(false);
        service.run();
        assertEquals(0, service.count());

        when(boss.entity.isValid()).thenReturn(true);
        service.run();
        service.stop();
        assertEquals(0, service.count());
        assertTrue(parts.stream().noneMatch(Entity::isValid));
    }

    @Test
    void neverMoreThanTwelve() {
        state.parts(List.of(BODY, BODY, BODY, CRYSTALS));
        service.run();
        assertEquals(12, service.count());
    }

    @Test
    void aLostPartComesBack() {
        service.run();
        parts.get(1).remove();
        for (int i = 0; i < 12; i++) {
            service.run();
        }
        assertEquals(4, service.count());
        assertEquals(5, parts.size());
    }

    @Test
    void hiddenTheyAreNotThere() {
        service.run();
        service.hide(boss.entity, true);
        service.run();
        assertEquals(0, service.count());
        service.hide(boss.entity, false);
        service.run();
        assertEquals(4, service.count());
    }

    @Test
    void nobodyNearNobodyMoves() {
        players.clear();
        service.run();
        assertEquals(List.of(), parts);
    }

    @Test
    void anOrphanIsRemovedWhenItsChunkLoads() {
        service.run();
        Husk orphan = parts.get(0);
        EntityAddToWorldEvent event = mock(EntityAddToWorldEvent.class);
        when(event.getEntity()).thenReturn(orphan);
        service.onAdd(event);
        assertEquals(0, later.size(), "la suya no");

        PartsService restarted = new PartsService(() -> List.of(), id -> null, later::add, () -> now, () -> tick,
                (mob, trigger) -> { });
        restarted.onAdd(event);
        later.forEach(Runnable::run);
        assertFalse(orphan.isValid());
    }

    @Test
    void aPartDropsNothing() {
        service.run();
        EntityDeathEvent death = mock(EntityDeathEvent.class);
        when(death.getEntity()).thenReturn(parts.get(0));
        List<org.bukkit.inventory.ItemStack> drops = new ArrayList<>(List.of(mock(org.bukkit.inventory.ItemStack.class)));
        when(death.getDrops()).thenReturn(drops);
        service.onDeath(death);
        assertEquals(List.of(), drops);
        assertEquals(4, service.count(), "el jefe sigue con las suyas");
    }

    /** El cuerpo de otra criatura no es un enemigo más. */
    @Test
    void isPartOnlyForParts() {
        service.run();
        assertTrue(PartsService.isPart(parts.get(0)));
        assertFalse(PartsService.isPart(boss.entity));
        assertEquals(MobTrigger.EXPOSED, MobTrigger.valueOf("EXPOSED"));
    }

}
