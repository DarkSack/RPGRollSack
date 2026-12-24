package com.sack.rpgroll.mobs.listener;

import com.sack.rpgroll.mobs.ai.AiService;
import com.sack.rpgroll.mobs.attack.AttackRunner;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobManager;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.engine.MobEngine;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.instance.MobInstanceService;
import com.sack.rpgroll.mobs.region.MobRegionManager;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Motor de comportamiento por polling — corre cada {@code MobsPlugin.AI_TICK_INTERVAL}.
 * Bukkit/Paper no expone el sistema real de pathfinding-goals de Minecraft
 * (interno de NMS), así que esto se simula con {@link Mob#getPathfinder()}
 * / {@link Mob#setTarget(LivingEntity)} —API estable— manejados a mano.
 * Los goals se evalúan EN ORDEN, el primero que aplica gana ese tick.
 * <p>
 * A propósito NO se llama {@code Mob#setAware(false)} al spawnear: aunque
 * la idea original era usarlo para que esta tarea fuera la única IA del
 * mob, en la práctica {@code setAware(false)} también bloquea la
 * ejecución del {@link Mob#getPathfinder()} (no solo el goal-selector
 * vanilla) — un mob "unaware" calcula el path pero nunca camina, quedando
 * parado para siempre. Bukkit/Paper no expone forma de desactivar solo el
 * goal-selector vanilla sin tocar el pathfinder, así que el trade-off
 * aceptado acá es: los goals vanilla del mob (wander, buscar objetivo,
 * etc.) siguen corriendo en paralelo, pero esta tarea reafirma el target
 * y el movimiento en cada tick, así que en la práctica domina.
 */
public class MobAITask implements Runnable {

    private static final double MELEE_RANGE = 2.2;
    private static final long PERIODIC_INTERVAL_MILLIS = 3000;

    private final MobEngine engine;
    private final MobInstanceService instanceService;
    private final MobRegionManager regionManager;
    private final MobManager mobManager;
    private final AttackRunner attacks;
    /** Quien lleva cerebro ({@code ai/}): aquí solo quedan sus ataques, habilidades y paseos. */
    private AiService ai;

    public MobAITask(MobEngine engine, MobInstanceService instanceService, MobRegionManager regionManager,
            MobManager mobManager, AttackRunner attacks) {
        this.engine = engine;
        this.instanceService = instanceService;
        this.regionManager = regionManager;
        this.mobManager = mobManager;
        this.attacks = attacks;
    }

    public void ai(AiService ai) {
        this.ai = ai;
    }

    /** Instantáneas por mundo de esta pasada (M06): todos los jugadores y solo los objetivos válidos. */
    private final java.util.Map<String, PlayerSnapshot> everyone = new java.util.HashMap<>();
    private final java.util.Map<String, PlayerSnapshot> targets = new java.util.HashMap<>();

    @Override
    public void run() {

        everyone.clear();
        targets.clear();

        for (UUID entityId : List.copyOf(engine.getActiveMobs().keySet())) {
            tickMob(entityId);
        }
    }

    private PlayerSnapshot everyone(org.bukkit.World world) {
        return everyone.computeIfAbsent(world.getName(), name -> PlayerSnapshot.capture(world, false));
    }

    private PlayerSnapshot targets(org.bukkit.World world) {
        return targets.computeIfAbsent(world.getName(), name -> PlayerSnapshot.capture(world, true));
    }

    private void tickMob(UUID entityId) {

        Entity entity = Bukkit.getEntity(entityId);

        if (!(entity instanceof LivingEntity mob) || mob.isDead() || !(mob instanceof Mob bukkitMob)) {
            return;
        }

        Optional<String> definitionIdOpt = instanceService.getDefinitionId(mob);
        Optional<ActiveMobState> stateOpt = engine.getState(entityId);

        if (definitionIdOpt.isEmpty() || stateOpt.isEmpty()) {
            return;
        }

        MobDefinition definition = mobManager.get(definitionIdOpt.get()).orElse(null);
        if (definition == null) {
            return;
        }

        ActiveMobState state = stateOpt.get();

        engine.ensureReskinAttached(mob, definition);
        tickPeriodic(mob, definition, state);
        tickPlayerRange(mob, definition, state);
        tickGoals(mob, bukkitMob, definition, state);
    }

    private void tickPeriodic(LivingEntity mob, MobDefinition definition, ActiveMobState state) {

        if (!state.isPeriodicDue(PERIODIC_INTERVAL_MILLIS)) {
            return;
        }

        state.markPeriodicFired();
        engine.runSkillsFor(MobTrigger.PERIODIC, mob, definition, state, findNearestTarget(mob, definition));
        spawnPhaseParticle(mob, definition, state);
    }

    /** Aura de la fase actual (M01): 12 partículas alrededor del mob cada pasada periódica. */
    private void spawnPhaseParticle(LivingEntity mob, MobDefinition definition, ActiveMobState state) {

        int index = state.phaseIndex();
        if (index < 0 || index >= definition.phases().size()) {
            return;
        }

        String raw = definition.phases().get(index).particleEffect();
        if (raw == null || raw.isBlank()) {
            return;
        }

        try {
            org.bukkit.Particle particle = org.bukkit.Particle.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            if (particle.getDataType() != Void.class) {
                return;
            }
            mob.getWorld().spawnParticle(particle, mob.getLocation().add(0, mob.getHeight() / 2, 0),
                    12, 0.6, mob.getHeight() / 2, 0.6, 0.01);
        } catch (IllegalArgumentException ignored) {
            // Partícula desconocida en el YAML: se ignora, como el resto de valores de texto libres.
        }
    }

    private void tickPlayerRange(LivingEntity mob, MobDefinition definition, ActiveMobState state) {

        double range = definition.ai().aggroRange();

        Location at = mob.getLocation();
        List<UUID> nearby = everyone(mob.getWorld()).within(at.getX(), at.getY(), at.getZ(), range);

        for (UUID id : nearby) {
            if (state.playersInRange().add(id)) {
                Player player = Bukkit.getPlayer(id);
                if (player != null) {
                    engine.runSkillsFor(MobTrigger.PLAYER_ENTER_RANGE, mob, definition, state, player);
                }
            }
        }

        state.playersInRange().retainAll(nearby);
    }

    private void tickGoals(LivingEntity mob, Mob bukkitMob, MobDefinition definition, ActiveMobState state) {

        // Huir va primero: atacar gana siempre que haya objetivo, y escrita detrás no llegaba a mirarse.
        if (!state.airborne() && !state.buried() && definition.ai().goals().stream().anyMatch("FLEE"::equalsIgnoreCase)
                && tryFlee(mob, bukkitMob, definition)) {
            return;
        }

        for (String goal : definition.ai().goals()) {

            if (runGoal(goal.toUpperCase(Locale.ROOT), mob, bukkitMob, definition, state)) {
                return;
            }
        }
    }

    private boolean runGoal(String goal, LivingEntity mob, Mob bukkitMob, MobDefinition definition,
            ActiveMobState state) {

        return switch (goal) {
            case "FLEE" -> tryFlee(mob, bukkitMob, definition);
            case "ATTACK_PLAYERS" -> tryAttack(mob, bukkitMob, definition, state);
            case "DEFEND_ALLY" -> tryDefendAlly(mob, bukkitMob, definition, state);
            case "GUARD_REGION" -> tryGuardRegion(mob, bukkitMob, definition);
            case "FOLLOW_LEADER" -> tryFollowLeader(mob, bukkitMob, definition);
            case "PATROL" -> tryPatrol(mob, bukkitMob, definition, state);
            case "STAY_STILL" -> true;
            default -> false;
        };
    }

    private boolean tryFlee(LivingEntity mob, Mob bukkitMob, MobDefinition definition) {

        double fleeThreshold = definition.ai().fleeHealthPercent();
        if (leads(mob) || fleeThreshold <= 0 || bukkitMob.getTarget() == null) {
            return false;
        }

        var maxHealthAttr = mob.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        double maxHealth = maxHealthAttr != null ? maxHealthAttr.getValue() : 20.0;
        double healthPercent = maxHealth <= 0 ? 0 : (mob.getHealth() / maxHealth) * 100.0;

        if (healthPercent > fleeThreshold) {
            return false;
        }

        LivingEntity target = bukkitMob.getTarget();
        org.bukkit.util.Vector back = mob.getLocation().toVector().subtract(target.getLocation().toVector());
        Location away = mob.getLocation().add(back.lengthSquared() < 0.01 ? new org.bukkit.util.Vector(8, 0, 0)
                : back.normalize().multiply(8));

        bukkitMob.getPathfinder().moveTo(away, definition.ai().moveSpeed());
        return true;
    }

    private boolean tryAttack(LivingEntity mob, Mob bukkitMob, MobDefinition definition, ActiveMobState state) {

        boolean led = leads(mob);
        LivingEntity target = led ? ai.target(mob) : findNearestTarget(mob, definition);
        if (target == null) {
            if (led ? state.fighting() : bukkitMob.getTarget() != null) {
                engine.runSkillsFor(MobTrigger.LOSE_TARGET, mob, definition, state, null);
                if (!led) {
                    bukkitMob.setTarget(null);
                }
            }
            state.fighting(false);
            return led && ai.steering(mob);
        }

        state.fighting(true);
        if (!led) {
            bukkitMob.setTarget(target);
        }

        if (attacks.tick(mob, definition, state, target, () -> {
            var arena = engine.arenaPlayers(mob);
            return arena != null ? arena : mob.getWorld().getPlayers();
        })) {
            bukkitMob.getPathfinder().stopPathfinding();
            return true;
        }

        // Bajo tierra no anda, y con alguien atrapado no muerde.
        if (state.airborne() || state.buried() || mob.getPassengers().stream().anyMatch(Player.class::isInstance)) {
            bukkitMob.getPathfinder().stopPathfinding();
            return true;
        }

        double distanceSquared = mob.getLocation().distanceSquared(target.getLocation());

        if (led && ai.steering(mob)) {
            // Rodea, retrocede o huye: ni muerde ni se le acerca.
            return true;
        }
        if (led && ai.holds(mob, target)) {
            // Ataca de lejos: acercarlo lo sacaba de su sitio cada medio segundo.
            return true;
        }
        if (distanceSquared <= MELEE_RANGE * MELEE_RANGE) {

            long now = System.currentTimeMillis();
            if (MeleePolicy.shouldMelee(hasNativeAttack(mob), definition.ai().melee())
                    && MeleePolicy.ready(state.lastMeleeMillis(), now, definition.ai().meleeCooldownMillis())) {

                double damage = engine.rollAttackDamage(definition, state) * instanceService.sizeDamageFactor(mob);
                if (damage > 0) {
                    ScriptedDamage.run(() -> target.damage(damage, mob));
                }
                state.markMelee(now);
            }

            engine.runSkillsFor(MobTrigger.ATTACK, mob, definition, state, target);
        } else {
            bukkitMob.getPathfinder().moveTo(target, definition.ai().moveSpeed());
        }

        return true;
    }

    private boolean leads(LivingEntity mob) {
        return ai != null && ai.leads(mob);
    }

    private boolean tryDefendAlly(LivingEntity mob, Mob bukkitMob, MobDefinition definition, ActiveMobState state) {

        if (leads(mob)) {
            return false;
        }

        for (Entity nearby : mob.getNearbyEntities(16, 16, 16)) {

            if (!(nearby instanceof Mob allyMob) || !(nearby instanceof LivingEntity allyLiving)) {
                continue;
            }

            if (instanceService.getDefinitionId(allyLiving).filter(id -> id.equals(definition.id())).isEmpty()) {
                continue;
            }

            if (allyMob.getTarget() instanceof Player attacker) {
                bukkitMob.setTarget(attacker);
                bukkitMob.getPathfinder().moveTo(attacker, definition.ai().moveSpeed());
                return true;
            }
        }

        return false;
    }

    private boolean tryGuardRegion(LivingEntity mob, Mob bukkitMob, MobDefinition definition) {

        String regionId = definition.ai().guardRegionId();
        if (regionId == null) {
            return false;
        }

        var region = regionManager.get(regionId);
        if (region.isEmpty()) {
            return false;
        }

        if (!region.get().contains(mob.getLocation())) {
            bukkitMob.setTarget(null);
            bukkitMob.getPathfinder().moveTo(region.get().center(), definition.ai().moveSpeed());
            return true;
        }

        return false;
    }

    private boolean tryFollowLeader(LivingEntity mob, Mob bukkitMob, MobDefinition definition) {

        for (Entity nearby : mob.getNearbyEntities(20, 20, 20)) {

            if (!(nearby instanceof LivingEntity ally) || ally.equals(mob)) {
                continue;
            }

            if (instanceService.getDefinitionId(ally).filter(id -> id.equals(definition.id())).isPresent()) {
                bukkitMob.getPathfinder().moveTo(ally, definition.ai().moveSpeed());
                return true;
            }
        }

        return false;
    }

    private boolean tryPatrol(LivingEntity mob, Mob bukkitMob, MobDefinition definition, ActiveMobState state) {

        List<String> points = definition.ai().patrolPoints();
        if (points.isEmpty()) {
            return false;
        }

        String[] parts = points.get(state.patrolIndex() % points.size()).split(",");
        if (parts.length != 3) {
            return false;
        }

        try {
            Location target = new Location(mob.getWorld(), Double.parseDouble(parts[0].trim()),
                    Double.parseDouble(parts[1].trim()), Double.parseDouble(parts[2].trim()));

            if (mob.getLocation().distanceSquared(target) <= 4) {
                state.advancePatrol(points.size());
            } else {
                bukkitMob.getPathfinder().moveTo(target, definition.ai().moveSpeed());
            }

            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static final java.util.Set<org.bukkit.entity.EntityType> NATIVE_ATTACKERS = java.util.EnumSet.of(
            org.bukkit.entity.EntityType.WOLF, org.bukkit.entity.EntityType.IRON_GOLEM,
            org.bukkit.entity.EntityType.POLAR_BEAR, org.bukkit.entity.EntityType.PANDA,
            org.bukkit.entity.EntityType.BEE, org.bukkit.entity.EntityType.LLAMA,
            org.bukkit.entity.EntityType.TRADER_LLAMA, org.bukkit.entity.EntityType.DOLPHIN,
            org.bukkit.entity.EntityType.GOAT, org.bukkit.entity.EntityType.FOX);

    /** El tipo base ya tiene ataque vanilla propio (M02). */
    private static boolean hasNativeAttack(LivingEntity mob) {
        return mob instanceof org.bukkit.entity.Enemy || NATIVE_ATTACKERS.contains(mob.getType());
    }

    private LivingEntity findNearestTarget(LivingEntity mob, MobDefinition definition) {

        double range = definition.ai().aggroRange();
        Location at = mob.getLocation();
        var arena = engine.arenaPlayers(mob);
        if (arena != null) {
            return arena.stream().filter(player -> AttackRunner.fights(player)
                            && player.getWorld().equals(mob.getWorld()))
                    .min(java.util.Comparator.comparingDouble(player -> player.getLocation().distanceSquared(at)))
                    .orElse(null);
        }

        return targets(mob.getWorld()).nearest(at.getX(), at.getY(), at.getZ(), range)
                .map(Bukkit::getPlayer)
                .map(LivingEntity.class::cast)
                .orElse(null);
    }

}
