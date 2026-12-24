package com.sack.rpgroll.mobs.flight;

import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.flight.Flight.Stage;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;

import org.bukkit.Location;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.util.Vector;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Mueve por el aire a las criaturas con {@code flight:}. Va por velocidad: así choca con los bloques. */
public final class FlightService implements Runnable, Listener {

    /** Cada cuántos ticks se ejecuta {@link #run}. */
    public static final long INTERVAL = 2;
    /** Sin arena, da vueltas donde despegó. */
    private static final double OWN_RADIUS = 14;
    private static final double SHARE = 0.6;
    /** Hueco que se deja bajo un techo. */
    private static final double HEADROOM = 3;
    private static final double FASTEST_DIVE = 2.5;

    /** Alrededor de dónde vuela y hasta dónde puede ir. */
    public record Arena(Location center, double radius) {
    }

    private static final class Path {
        private Arena arena;
        /** 1 o -1: hacia qué lado gira. */
        private int turn = 1;
        private Location dive;
        private long diveAt;
    }

    private final Supplier<? extends Collection<ActiveMobState>> states;
    private final Function<UUID, Entity> entities;
    private final Function<LivingEntity, Arena> arenas;
    private final Sky sky;
    private final LongSupplier clock;
    private final BiConsumer<LivingEntity, MobTrigger> triggers;
    private final Map<UUID, Path> paths = new HashMap<>();

    /** @param arenas la arena de esa criatura, o {@code null} si no pelea en ninguna */
    public FlightService(Supplier<? extends Collection<ActiveMobState>> states, Function<UUID, Entity> entities,
            Function<LivingEntity, Arena> arenas, Sky sky, LongSupplier clock,
            BiConsumer<LivingEntity, MobTrigger> triggers) {
        this.states = states;
        this.entities = entities;
        this.arenas = arenas;
        this.sky = sky;
        this.clock = clock;
        this.triggers = triggers;
    }

    @Override
    public void run() {
        List<ActiveMobState> flyers = states.get().stream().filter(state -> state.flight() != null).toList();
        paths.keySet().removeIf(id -> flyers.stream().noneMatch(state -> state.entityId().equals(id)));
        for (ActiveMobState state : flyers) {
            if (entities.apply(state.entityId()) instanceof Mob mob && mob.isValid() && !mob.isDead()) {
                tick(mob, state);
            }
        }
    }

    private void tick(Mob mob, ActiveMobState state) {

        Flight flight = state.flight();
        Stage before = flight.stage();
        Location at = mob.getLocation();
        double altitude = sky.below(at);
        // Sin nadie con quien pelear, ni despega ni se queda arriba.
        double above = state.fighting() ? sky.above(at, mob.getHeight()) : 0;
        Stage stage = flight.next(clock.getAsLong(), above, altitude, state.attacking());
        Path path = paths.computeIfAbsent(mob.getUniqueId(), id -> new Path());

        if (stage != before && stage == Stage.RISING) {
            Arena arena = arenas.apply(mob);
            path.arena = arena != null ? arena : new Arena(at, OWN_RADIUS);
            path.dive = null;
            mob.setGravity(false);
            mob.getPathfinder().stopPathfinding();
            triggers.accept(mob, MobTrigger.TAKE_OFF);
        }
        switch (stage) {
            case GROUND, STUNNED -> {
                // También al recargar su chunk: la gravedad quitada se guarda con la criatura.
                if (!mob.hasGravity()) {
                    release(mob);
                }
            }
            case RISING, AIR -> {
                if (state.attacking()) {
                    mob.setVelocity(new Vector());
                } else {
                    circle(mob, flight.definition(), path, at, altitude, above);
                }
            }
            case LANDING -> land(mob, path, at, altitude);
        }
    }

    private void circle(Mob mob, FlightDefinition definition, Path path, Location at, double altitude, double above) {

        double height = Math.min(definition.height(), altitude + above - HEADROOM);
        Vector motion = motion(definition, path, at, height - altitude);
        if (sky.blocked(at, mob.getHeight(), motion)) {
            path.turn = -path.turn;
            motion = motion(definition, path, at, height - altitude);
            if (sky.blocked(at, mob.getHeight(), motion)) {
                motion = new Vector(0, motion.getY(), 0);
            }
        }
        go(mob, motion);
    }

    /** Hacia el punto del círculo que va un poco por delante. */
    private static Vector motion(FlightDefinition definition, Path path, Location at, double climb) {
        double radius = Math.max(3, path.arena.radius() * SHARE);
        double dx = at.getX() - path.arena.center().getX();
        double dz = at.getZ() - path.arena.center().getZ();
        double angle = Math.atan2(dz, dx) + path.turn * 3 / radius;
        Vector to = new Vector(path.arena.center().getX() + Math.cos(angle) * radius - at.getX(), 0,
                path.arena.center().getZ() + Math.sin(angle) * radius - at.getZ());
        double flat = Math.min(definition.speed(), to.length());
        return (flat < 1e-3 ? new Vector() : to.normalize().multiply(flat))
                .setY(Math.clamp(climb * 0.3, -definition.speed(), definition.speed()));
    }

    private void land(Mob mob, Path path, Location at, double altitude) {

        if (path.dive == null) {
            go(mob, new Vector(0, -Math.clamp(altitude, 0.1, 0.5), 0));
            return;
        }
        Vector left = path.dive.toVector().subtract(at.toVector());
        double ticks = Math.max(1, (path.diveAt - clock.getAsLong()) / 50.0);
        double pace = left.length() / ticks;
        // Espera arriba y cae al final: si no, bajaría despacio y se vería venir de otra manera.
        go(mob, ticks > INTERVAL && pace < 1 ? new Vector()
                : left.length() < 0.1 ? new Vector(0, -0.5, 0)
                : left.normalize().multiply(Math.min(pace, FASTEST_DIVE)));
    }

    private static void go(Mob mob, Vector motion) {
        if (Math.hypot(motion.getX(), motion.getZ()) > 0.05) {
            float yaw = (float) Math.toDegrees(Math.atan2(-motion.getX(), motion.getZ()));
            mob.setRotation(yaw, 0);
            mob.setBodyYaw(yaw);
        }
        mob.setVelocity(motion);
    }

    /** Cae en picado para llegar a {@code at} dentro de {@code millis}. En el suelo no hace nada. */
    public void dive(LivingEntity mob, Location at, long millis) {
        states.get().stream().filter(state -> state.entityId().equals(mob.getUniqueId()) && state.flight() != null
                && state.flight().stage().up()).findFirst().ifPresent(state -> {
                    Path path = paths.computeIfAbsent(mob.getUniqueId(), id -> new Path());
                    path.dive = sky.ground(at.clone().add(0, 0.5, 0));
                    path.diveAt = clock.getAsLong() + millis;
                    state.flight().land();
                });
    }

    /** Vuelve a pesar y deja de moverse. */
    public void release(LivingEntity mob) {
        mob.setGravity(true);
        mob.setVelocity(new Vector());
    }

    private ActiveMobState flyer(Entity entity) {
        return states.get().stream().filter(state -> state.flight() != null
                && state.entityId().equals(entity.getUniqueId())).findFirst().orElse(null);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFall(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && flyer(event.getEntity()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {

        ActiveMobState state = flyer(event.getEntity());
        if (state == null || !(event.getEntity() instanceof LivingEntity mob)) {
            return;
        }
        AttributeInstance health = VariantApplier.instance(mob, "max_health");
        boolean up = state.flight().stage().up();
        state.flight().hurt(event.getFinalDamage() * 100 / health.getValue());
        if (up && state.flight().stage() == Stage.STUNNED) {
            release(mob);
            triggers.accept(mob, MobTrigger.KNOCKED_DOWN);
        }
    }

    /** Antes de que el motor la olvide: cae, no se queda colgada en el aire. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (flyer(event.getEntity()) != null) {
            release(event.getEntity());
        }
    }

}
