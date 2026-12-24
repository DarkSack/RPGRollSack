package com.sack.rpgroll.mobs.parts;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.parts.PartDefinition.Follow;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Husk;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Pone, mueve, rompe y retira las partes de cada criatura con {@code parts:}, y le pasa a ella los golpes que reciben. Cada
 * parte es una criatura sin IA que no se guarda con el mundo.
 */
public final class PartsService implements Runnable, Listener {

    /** Cada cuántos ticks se ejecuta {@link #run}. */
    public static final long INTERVAL = 2;
    private static final double SEEN = 48;
    /** Si otro plugin no deja aparecer una parte, no se insiste en cada pasada. */
    private static final int RETRY_PASSES = 10;
    private static final NamespacedKey PART = new NamespacedKey("rpgroll-mobs", "part_of");

    private static final class Part {
        private final PartDefinition definition;
        private final int index;
        /** En cadena, bloques hasta la cabeza. */
        private final double behind;
        /** Pegada, su sitio en el cuerpo. */
        private final Vector at;
        private LivingEntity entity;
        private int retry;

        private Part(PartDefinition definition, int index, double behind, Vector at) {
            this.definition = definition;
            this.index = index;
            this.behind = behind;
            this.at = at;
        }

        private boolean there() {
            return entity != null && entity.isValid() && !entity.isDead();
        }
    }

    private static final class Body {
        private final LivingEntity owner;
        private final ActiveMobState state;
        private final List<Part> parts = new ArrayList<>();
        private final Trail trail;
        private final Coat coat;
        private final Hits hits = new Hits();
        private boolean hidden;
        private int passes;

        private Body(LivingEntity owner, ActiveMobState state) {
            this.owner = owner;
            this.state = state;
            double behind = 0;
            for (PartDefinition definition : state.parts()) {
                for (int i = 0; i < definition.count() && parts.size() < PartsParser.MOST; i++) {
                    boolean chain = definition.follow() == Follow.CHAIN;
                    behind += chain ? definition.spacing() : 0;
                    parts.add(new Part(definition, parts.size(), behind, chain ? null : definition.at().get(i)));
                }
            }
            this.trail = new Trail(behind);
            this.coat = new Coat(parts.stream().map(part -> part.definition).toList());
        }
    }

    private final Supplier<? extends Collection<ActiveMobState>> states;
    private final Function<UUID, Entity> entities;
    private final Consumer<Runnable> later;
    private final LongSupplier clock;
    private final IntSupplier tick;
    private final BiConsumer<LivingEntity, MobTrigger> triggers;
    private final Map<UUID, Body> bodies = new HashMap<>();
    /** De quién es cada parte viva. */
    private final Map<UUID, Body> owners = new HashMap<>();
    /** Está pasando a la criatura el golpe de una parte. */
    private boolean passing;
    private double passed;

    /** @param later para el tick siguiente */
    public PartsService(Supplier<? extends Collection<ActiveMobState>> states, Function<UUID, Entity> entities,
            Consumer<Runnable> later, LongSupplier clock, IntSupplier tick,
            BiConsumer<LivingEntity, MobTrigger> triggers) {
        this.states = states;
        this.entities = entities;
        this.later = later;
        this.clock = clock;
        this.tick = tick;
        this.triggers = triggers;
    }

    /** ¿Es una parte de otra criatura? Ni variante, ni rareza, ni cerebro propio. */
    public static boolean isPart(Entity entity) {
        return entity instanceof Husk && entity.getPersistentDataContainer().has(PART);
    }

    // ------------------------------------------------------------ Ponerlas y moverlas

    @Override
    public void run() {

        List<ActiveMobState> with = states.get().stream().filter(state -> !state.parts().isEmpty()).toList();
        for (Body body : List.copyOf(bodies.values())) {
            if (with.stream().noneMatch(state -> state == body.state) || !body.owner.isValid() || body.owner.isDead()) {
                detach(body.owner);
            }
        }
        for (ActiveMobState state : with) {
            if (entities.apply(state.entityId()) instanceof LivingEntity owner && owner.isValid() && !owner.isDead()
                    && seen(owner)) {
                follow(bodies.computeIfAbsent(owner.getUniqueId(), id -> new Body(owner, state)));
            }
        }
    }

    private static boolean seen(LivingEntity owner) {
        Location at = owner.getLocation();
        return owner.getWorld().getPlayers().stream()
                .anyMatch(player -> player.getLocation().distanceSquared(at) <= SEEN * SEEN);
    }

    private void follow(Body body) {

        Location at = body.owner.getLocation();
        if (!body.trail.add(at.toVector())) {
            body.trail.reset(at.toVector(), at.getDirection());
        }
        body.passes++;
        long now = clock.getAsLong();
        for (Part part : body.parts) {
            boolean wanted = !body.hidden && !body.state.shed().contains(part.definition.id())
                    && body.coat.whole(part.index, now);
            if (!wanted) {
                remove(part);
                continue;
            }
            Location to = place(body, part, at);
            if (part.there()) {
                part.entity.teleport(to);
                part.entity.setBodyYaw(to.getYaw());
            } else if (part.retry-- <= 0) {
                remove(part);
                spawn(body, part, to);
            }
            if (body.passes % RETRY_PASSES == 1 && part.there()) {
                // Como a cualquier otra: el plugin de modelos puede haber arrancado después.
                ModelsIntegration.ensureAttached(part.entity, part.definition.model(), null);
            }
        }
    }

    private static Location place(Body body, Part part, Location owner) {

        Location to = owner.clone();
        if (part.at != null) {
            double yaw = Math.toRadians(body.owner.getBodyYaw());
            double scale = scale(body.owner);
            Vector at = part.at;
            return to.add((at.getX() * Math.cos(yaw) - at.getZ() * Math.sin(yaw)) * scale, at.getY() * scale,
                    (at.getX() * Math.sin(yaw) + at.getZ() * Math.cos(yaw)) * scale);
        }
        Vector here = body.trail.behind(part.behind).orElseGet(owner::toVector);
        Vector ahead = body.trail.behind(Math.max(0, part.behind - part.definition.spacing() / 2)).orElse(here)
                .clone().subtract(here);
        to.set(here.getX(), here.getY(), here.getZ());
        if (Math.hypot(ahead.getX(), ahead.getZ()) > 0.01) {
            to.setYaw((float) Math.toDegrees(Math.atan2(-ahead.getX(), ahead.getZ())));
        }
        to.setPitch(0);
        return to;
    }

    private static double scale(LivingEntity mob) {
        AttributeInstance scale = VariantApplier.instance(mob, "scale");
        return scale == null ? 1 : scale.getValue();
    }

    private void spawn(Body body, Part part, Location at) {

        LivingEntity spawned = at.getWorld().spawn(at, Husk.class, SpawnReason.CUSTOM, husk -> {
            husk.getPersistentDataContainer().set(PART, PersistentDataType.STRING, body.owner.getUniqueId().toString());
            husk.setPersistent(false);
            husk.setRemoveWhenFarAway(false);
            husk.setAdult();
            husk.setAI(false);
            husk.setGravity(false);
            husk.setSilent(true);
            husk.setCollidable(false);
            husk.setCanPickupItems(false);
            husk.getEquipment().clear();
            AttributeInstance scale = VariantApplier.instance(husk, "scale");
            if (scale != null) {
                scale.setBaseValue(part.definition.scale());
            }
            owners.put(husk.getUniqueId(), body);
        });
        part.retry = RETRY_PASSES;
        part.entity = spawned;
        if (part.there()) {
            ModelsIntegration.ensureAttached(spawned, part.definition.model(), null);
        }
    }

    private void remove(Part part) {
        if (part.entity != null) {
            owners.remove(part.entity.getUniqueId());
            ModelsIntegration.remove(part.entity);
            part.entity.remove();
            part.entity = null;
            part.retry = 0;
        }
    }

    /** Se va con todas sus partes. */
    public void detach(LivingEntity owner) {
        Body body = bodies.remove(owner.getUniqueId());
        if (body != null) {
            body.parts.forEach(this::remove);
        }
    }

    public void stop() {
        List.copyOf(bodies.values()).forEach(body -> detach(body.owner));
    }

    /** Escondidas no están en el mundo: ni se ven ni se les pega. Al volver, salen detrás de donde esté. */
    public void hide(LivingEntity owner, boolean hidden) {
        Body body = bodies.get(owner.getUniqueId());
        if (body == null || body.hidden == hidden) {
            return;
        }
        body.hidden = hidden;
        if (hidden) {
            body.parts.forEach(this::remove);
        } else {
            body.trail.reset(owner.getLocation().toVector(), owner.getLocation().getDirection());
        }
    }

    /** Las partes vivas, para {@code /mobadmin perf}. */
    public int count() {
        return owners.size();
    }

    // ------------------------------------------------------------ Golpes

    /** Antes que nadie: los demás plugins calculan el golpe una vez, ya sobre la criatura. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {

        Body whole = bodies.get(event.getEntity().getUniqueId());
        if (whole != null) {
            // Un barrido que ya ha contado en una parte no vuelve a contar en ella.
            if (passing) {
                // Quien escuchara antes (el crítico de RPGRoll) ya lo multiplicó en la parte.
                event.setDamage(passed);
            } else if (event instanceof EntityDamageByEntityEvent by && !first(whole, by)) {
                event.setCancelled(true);
            }
            return;
        }
        if (!isPart(event.getEntity()) || event.getCause() == DamageCause.KILL) {
            return;
        }
        event.setCancelled(true);
        Body body = owners.get(event.getEntity().getUniqueId());
        if (body == null || !(event instanceof EntityDamageByEntityEvent by) || own(body, by) || !first(body, by)) {
            return;
        }
        Part part = body.parts.stream().filter(p -> event.getEntity().equals(p.entity)).findFirst().orElse(null);
        if (part == null) {
            return;
        }
        if (body.coat.hurt(part.index, event.getDamage(), clock.getAsLong())) {
            shatter(body, part);
        }
        if (part.definition.damage() > 0) {
            pass(body.owner, event, event.getDamage() * part.definition.damage());
        }
    }

    private void pass(LivingEntity owner, EntityDamageEvent event, double damage) {
        // Dos que pegan a la vez en dos partes cuentan los dos.
        owner.setNoDamageTicks(0);
        passing = true;
        passed = damage;
        try {
            owner.damage(damage, event.getDamageSource());
        } finally {
            passing = false;
        }
    }

    private boolean first(Body body, EntityDamageByEntityEvent event) {
        Entity by = event.getDamager();
        return body.hits.first(by.getUniqueId(), by instanceof Projectile ? by.getUniqueId() : null, tick.getAsInt());
    }

    /** Sus propios golpes y los de sus partes. */
    private static boolean own(Body body, EntityDamageByEntityEvent event) {
        Object from = event.getDamager() instanceof Projectile shot ? shot.getShooter() : event.getDamager();
        return body.owner.equals(from) || from instanceof Entity entity && isPart(entity);
    }

    private void shatter(Body body, Part part) {

        Location at = part.entity.getLocation().add(0, part.entity.getHeight() / 2, 0);
        at.getWorld().spawnParticle(Particle.CLOUD, at, 20, 0.4, 0.4, 0.4, 0.05);
        at.getWorld().playSound(at, "block.amethyst_cluster.break", 2, 0.7f);
        // En el tick siguiente: ahora mismo está recibiendo el golpe.
        later.accept(() -> remove(part));
        triggers.accept(body.owner, MobTrigger.PART_BROKEN);
        if (part.definition.armor() && armor(body) == 1) {
            triggers.accept(body.owner, MobTrigger.EXPOSED);
        }
    }

    /** La coraza, cuando los demás plugins ya han dicho cuánto daño es. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onArmor(EntityDamageEvent event) {
        Body body = bodies.get(event.getEntity().getUniqueId());
        if (body == null || body.hidden || event.getCause() == DamageCause.KILL) {
            return;
        }
        event.setDamage(event.getDamage() * armor(body));
    }

    /** Las partes que una fase le ha quitado ya no protegen. */
    private double armor(Body body) {
        boolean left = body.parts.stream().anyMatch(part -> part.definition.armor()
                && !body.state.shed().contains(part.definition.id()));
        return left ? body.coat.factor(clock.getAsLong()) : 1;
    }

    // ------------------------------------------------------------ No son criaturas de verdad

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (event.getTarget() != null && isPart(event.getTarget())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFire(EntityCombustEvent event) {
        if (isPart(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (isPart(event.getEntity())) {
            event.getDrops().clear();
            event.setDroppedExp(0);
            return;
        }
        detach(event.getEntity());
    }

    /** Una parte sin dueño: se quedó de una caída del servidor. */
    @EventHandler
    public void onAdd(EntityAddToWorldEvent event) {
        Entity entity = event.getEntity();
        if (isPart(entity) && !owners.containsKey(entity.getUniqueId())) {
            later.accept(entity::remove);
        }
    }

}
