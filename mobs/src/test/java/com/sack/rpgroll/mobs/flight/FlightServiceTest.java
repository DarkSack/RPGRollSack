package com.sack.rpgroll.mobs.flight;

import com.destroystokyo.paper.entity.Pathfinder;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.flight.Flight.Stage;
import com.sack.rpgroll.mobs.overhaul.FakeMob;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Husk;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Un jefe que vuela sobre un llano a y = 64, con una pared que se pone a mano. */
class FlightServiceTest {

    private static final double GROUND = 64;

    private final World world = mock(World.class);
    private final FakeMob<Husk> boss = new FakeMob<>(Husk.class, EntityType.HUSK, world, Map.of("max_health", 1000.0));
    private final ActiveMobState state = new ActiveMobState(boss.entity.getUniqueId(), "dragon", List.of());
    private final List<ActiveMobState> states = new ArrayList<>(List.of(state));
    private final List<MobTrigger> triggers = new ArrayList<>();
    private Location at = new Location(world, 3, GROUND, 0);
    private Vector velocity = new Vector();
    private boolean gravity = true;
    private double ceiling = 100;
    /** Nadie pasa de esta x. */
    private double wall = 1000;
    private long now;
    private FlightService.Arena arena = new FlightService.Arena(new Location(world, 0, GROUND, 0), 20);

    private final Sky sky = new Sky() {
        @Override
        public double below(Location from) {
            return from.getY() - GROUND;
        }

        @Override
        public double above(Location feet, double height) {
            return ceiling - feet.getY() - height;
        }

        @Override
        public boolean blocked(Location feet, double height, Vector motion) {
            return feet.getX() + motion.clone().normalize().getX() * 2 > wall;
        }
    };
    private final FlightService service = new FlightService(() -> states,
            id -> id.equals(boss.entity.getUniqueId()) ? boss.entity : null, mob -> arena, sky, () -> now,
            (mob, trigger) -> triggers.add(trigger));
    private org.mockito.MockedStatic<com.sack.rpgroll.mobs.overhaul.variant.VariantApplier> attributes;

    FlightServiceTest() {
        when(boss.entity.getLocation()).thenAnswer(call -> at.clone());
        when(boss.entity.getHeight()).thenReturn(2.0);
        when(boss.entity.getPathfinder()).thenReturn(mock(Pathfinder.class));
        when(boss.entity.hasGravity()).thenAnswer(call -> gravity);
        doAnswer(call -> gravity = call.getArgument(0)).when(boss.entity).setGravity(anyBoolean());
        doAnswer(call -> velocity = call.<Vector>getArgument(0).clone()).when(boss.entity).setVelocity(any());
        state.flight(new Flight(new FlightDefinition(7, 0.5, 10_000, 14_000, 6, 4000)));
        state.fighting(true);
    }

    @BeforeEach
    void open() {
        attributes = FakeMob.attributes();
    }

    @AfterEach
    void close() {
        attributes.close();
    }

    /** Pasadas de 2 ticks, con la criatura moviéndose a la velocidad que le ponen. */
    private void pass(double seconds) {
        for (int i = 0; i < seconds * 10; i++) {
            now += 100;
            service.run();
            at.add(velocity.clone().multiply(2));
            at.setY(Math.max(GROUND, at.getY()));
        }
    }

    private EntityDamageEvent hit(double damage, DamageCause cause) {
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getEntity()).thenReturn(boss.entity);
        when(event.getCause()).thenReturn(cause);
        when(event.getFinalDamage()).thenReturn(damage);
        service.onHurt(event);
        return event;
    }

    @Test
    void circlesAboveTheArena() {
        pass(16);
        assertEquals(List.of(MobTrigger.TAKE_OFF), triggers);
        assertFalse(gravity);
        for (int i = 0; i < 80; i++) {
            Location before = at.clone();
            pass(0.1);
            assertEquals(GROUND + 7, at.getY(), 1.2);
            assertTrue(Math.hypot(at.getX(), at.getZ()) <= 20, "dentro de la arena");
            assertTrue(before.distance(at) <= 0.5 * 2 * 1.5, "sin saltos: " + before.distance(at));
        }
        assertEquals(12, Math.hypot(at.getX(), at.getZ()), 2);
    }

    @Test
    void comesBackToTheGround() {
        pass(30);
        assertTrue(gravity);
        assertEquals(Stage.GROUND, state.flight().stage());
        assertEquals(GROUND, at.getY(), 0.7);
    }

    @Test
    void aWallTurnsItAround() {
        pass(15);
        wall = 8;
        at = new Location(world, 5, GROUND + 7, -10);
        for (int i = 0; i < 70; i++) {
            pass(0.1);
            assertTrue(at.getX() <= wall, "atraviesa la pared: " + at.getX());
        }
        assertTrue(Math.hypot(velocity.getX(), velocity.getZ()) > 0.1, "sigue volando");
    }

    @Test
    void aLowCeilingKeepsItLower() {
        ceiling = GROUND + 8;
        pass(18);
        assertEquals(Stage.AIR, state.flight().stage());
        assertTrue(at.getY() + 2 < ceiling - 2, "pegado al techo: " + at.getY());
    }

    @Test
    void hoversWhileItAttacks() {
        pass(17);
        state.attacking(true);
        pass(0.1);
        assertEquals(new Vector(), velocity);
    }

    @Test
    void nobodyLeftMeansBackToTheGround() {
        pass(17);
        state.fighting(false);
        pass(3);
        assertEquals(Stage.GROUND, state.flight().stage());
        pass(30);
        assertEquals(Stage.GROUND, state.flight().stage());
    }

    @Test
    void enoughHitsDropIt() {
        pass(17);
        hit(30, DamageCause.PROJECTILE);
        assertFalse(gravity);
        hit(30, DamageCause.PROJECTILE);
        assertTrue(gravity);
        assertEquals(new Vector(), velocity);
        assertEquals(List.of(MobTrigger.TAKE_OFF, MobTrigger.KNOCKED_DOWN), triggers);
        assertTrue(state.airborne(), "aturdido, no le manda nadie");
    }

    @Test
    void neverTakesFallDamage() {
        EntityDamageEvent fall = mock(EntityDamageEvent.class);
        when(fall.getEntity()).thenReturn(boss.entity);
        when(fall.getCause()).thenReturn(DamageCause.FALL);
        service.onFall(fall);
        verify(fall).setCancelled(true);

        EntityDamageEvent lava = mock(EntityDamageEvent.class);
        when(lava.getEntity()).thenReturn(boss.entity);
        when(lava.getCause()).thenReturn(DamageCause.LAVA);
        service.onFall(lava);
        verify(lava, never()).setCancelled(anyBoolean());
    }

    @Test
    void dyingInTheAirItFalls() {
        pass(17);
        EntityDeathEvent death = mock(EntityDeathEvent.class);
        when(death.getEntity()).thenReturn(boss.entity);
        service.onDeath(death);
        assertTrue(gravity);
        assertEquals(new Vector(), velocity);
    }

    /** La gravedad quitada se guarda con la criatura: al volver, su estado es nuevo y empieza en el suelo. */
    @Test
    void reloadedInTheAirItFalls() {
        gravity = false;
        pass(0.1);
        assertTrue(gravity);
    }

    @Test
    void aDiveArrivesOnTime() {
        pass(17);
        service.dive(boss.entity, new Location(world, 0, GROUND, 0), 1500);
        pass(1);
        assertTrue(at.getY() > GROUND + 3, "espera arriba");
        pass(0.7);
        assertEquals(0, at.distance(new Location(world, 0, GROUND, 0)), 1.2);
        assertEquals(Stage.GROUND, state.flight().stage());
    }

    @Test
    void divingFromTheGroundDoesNothing() {
        service.dive(boss.entity, new Location(world, 0, GROUND, 0), 0);
        pass(1);
        assertEquals(new Vector(), velocity);
    }

    @Test
    void withoutAnArenaItStaysWhereItTookOff() {
        arena = null;
        at = new Location(world, 500, GROUND, 500);
        for (int i = 0; i < 24; i++) {
            pass(1);
            assertTrue(at.distance(new Location(world, 500, GROUND, 500)) < 16);
        }
    }

}
