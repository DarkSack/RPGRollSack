package com.sack.rpgroll.mobs.attack;

import com.sack.rpgroll.mobs.attack.AttackDefinition.Shape;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobPhase;
import com.sack.rpgroll.mobs.engine.ActiveMobState;
import com.sack.rpgroll.mobs.engine.ScriptedDamage;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.action.OverhaulActions;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.MobActionContext;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Lleva los ataques de una criatura, uno cada vez: fija la forma, avisa con partículas, sonido y animación, y al acabar el
 * aviso alcanza a los jugadores que sigan dentro.
 */
public final class AttackRunner {

    private static final int REDRAW_TICKS = 5;
    /** Hasta cuántas veces su tamaño se alejan las marcas sueltas. */
    private static final double SCATTER = 3;
    private static final long STILL_AFTER = 2000;
    private static final NamespacedKey STILL = new NamespacedKey("rpgroll-mobs", "attacking");

    private final ActionRegistry actions;
    private final BiConsumer<Runnable, Long> later;
    private final LongSupplier clock;
    private final DoubleSupplier random;
    private final Predicate<AttackDefinition> usable;

    public AttackRunner(ActionRegistry actions, BiConsumer<Runnable, Long> later, LongSupplier clock,
            DoubleSupplier random) {
        this(actions, later, clock, random, attack -> true);
    }

    /** @param usable falso: ese ataque no sale ahora (le falta su hechizo); se pregunta cada vez */
    public AttackRunner(ActionRegistry actions, BiConsumer<Runnable, Long> later, LongSupplier clock,
            DoubleSupplier random, Predicate<AttackDefinition> usable) {
        this.usable = usable;
        this.actions = actions;
        this.later = later;
        this.clock = clock;
        this.random = random;
    }

    /** ¿Se le puede hacer daño? */
    public static boolean fights(Player player) {
        return player.isValid() && !player.isDead()
                && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE);
    }

    /**
     * Empieza un ataque si toca.
     *
     * @param reachable a quién puede alcanzar; se pregunta también al acabar el aviso
     * @return true mientras avisa: ni anda ni muerde
     */
    public boolean tick(LivingEntity mob, MobDefinition definition, ActiveMobState state, LivingEntity target,
            Supplier<? extends Collection<? extends Player>> reachable) {

        if (definition.attacks().isEmpty()) {
            return false;
        }
        long now = clock.getAsLong();
        boolean still = state.stillSince(target.getLocation(), now) >= STILL_AFTER;
        if (state.attacking()) {
            return true;
        }
        if (now < state.nextAttackMillis()) {
            return false;
        }
        MobPhase phase = state.phaseIndex() >= 0 && state.phaseIndex() < definition.phases().size()
                ? definition.phases().get(state.phaseIndex()) : null;
        Moment moment = Moment.of(mob, target, reachable.get(), still);
        String follow = state.followUp();
        boolean chained = follow != null;
        state.followUp(null);
        double away = mob.getLocation().distance(target.getLocation());
        List<AttackDefinition> ready = definition.attacks().list().stream().filter(usable).toList();
        AttackDefinition attack = !chained ? null : ready.stream()
                .filter(a -> a.id().equals(follow) && away <= a.maxRange()).findFirst().orElse(null);
        attack = attack != null ? attack : AttackPicker.pick(ready,
                phase == null ? Map.of() : phase.attackWeights(), away,
                id -> state.attackReadyMillis(id) > now, state.lastAttacks(), moment, random).orElse(null);
        if (attack == null) {
            return false;
        }

        long rest = phase != null && phase.attackEveryMillis() != null ? phase.attackEveryMillis()
                : definition.attacks().everyMillis();
        state.attackStarted(attack.id(), now + attack.cooldownMillis());
        still(mob, true);
        List<AttackArea> areas = areas(attack, mob, target, reachable.get());
        float yaw = yaw(areas.getFirst());
        List<Location> marks = attack.atTarget() || attack.shape() == Shape.MARKS
                ? areas.stream().map(area -> new Location(mob.getWorld(), area.x(), area.y() + 0.2, area.z())).toList()
                : List.of(target.getLocation().add(0, target.getHeight() / 2, 0));
        if (attack.sound() != null) {
            mob.getWorld().playSound(mob.getLocation(), attack.sound(), 1.5f, 1);
        }
        if (attack.animation() != null) {
            ModelsIntegration.play(mob, attack.animation(), false);
        }
        actions.executeAll(attack.start(), new MobActionContext(mob, definition, target, marks));
        step(new Swing(mob, definition, state, target, reachable, attack, areas, marks, yaw, rest, chained ? null : phase), attack.warnTicks());
        return true;
    }

    /** @param combo la fase, si tras este puede encadenar otro; el encadenado no encadena */
    private record Swing(LivingEntity mob, MobDefinition definition, ActiveMobState state, LivingEntity target,
            Supplier<? extends Collection<? extends Player>> reachable, AttackDefinition attack, List<AttackArea> areas,
            List<Location> marks, float yaw, long rest, MobPhase combo) {
    }

    private void step(Swing swing, int ticksLeft) {

        LivingEntity mob = swing.mob();
        if (!mob.isValid() || mob.isDead()) {
            swing.state().attacking(false);
            return;
        }
        draw(swing);
        if (ticksLeft > 0) {
            mob.setRotation(swing.yaw(), 0);
            int next = Math.min(REDRAW_TICKS, ticksLeft);
            later.accept(() -> step(swing, ticksLeft - next), (long) next);
            return;
        }
        still(mob, false);
        swing.state().attacking(false);
        MobPhase combo = swing.combo();
        boolean follows = combo != null && swing.attack().then() != null && random.getAsDouble() < combo.combo()
                && swing.definition().attacks().list().stream().anyMatch(a -> a.id().equals(swing.attack().then()) && usable.test(a));
        swing.state().followUp(follows ? swing.attack().then() : null);
        swing.state().restUntil(clock.getAsLong() + (follows ? Math.min(combo.comboRestMillis(), swing.rest()) : swing.rest()));
        land(swing);
    }

    private void land(Swing swing) {

        LivingEntity mob = swing.mob();
        double factor = swing.state().statMultiplier("damage");
        ScriptedDamage.run(() -> {
            for (Player player : List.copyOf(swing.reachable().get())) {
                Location at = player.getLocation();
                if (fights(player) && mob.getWorld().equals(player.getWorld())
                        && swing.areas().stream().anyMatch(area -> area.contains(at.getX(), at.getY(), at.getZ()))) {
                    actions.executeAll(scaled(swing.attack().hit(), factor),
                            new MobActionContext(mob, swing.definition(), player, swing.marks()));
                }
            }
            LivingEntity target = swing.target();
            boolean there = target.isValid() && !target.isDead() && mob.getWorld().equals(target.getWorld());
            actions.executeAll(scaled(swing.attack().end(), factor),
                    new MobActionContext(mob, swing.definition(), there ? target : null, swing.marks()));
        });
    }

    /** Las acciones con su daño, o la potencia de su hechizo, multiplicados por la fase. */
    private static List<MobAction> scaled(List<MobAction> actions, double factor) {
        return actions.stream().map(action -> {
            String key = switch (action.type()) {
                case "DAMAGE" -> "amount";
                case "CAST_SPELL" -> "power";
                default -> null;
            };
            if (key == null) {
                return action;
            }
            Map<String, String> params = new HashMap<>(action.params());
            params.put(key, String.valueOf(Double.parseDouble(action.param(key, "1")) * factor));
            return new MobAction(action.type(), params);
        }).toList();
    }

    private List<AttackArea> areas(AttackDefinition attack, LivingEntity mob, LivingEntity target,
            Collection<? extends Player> reachable) {

        Location from = mob.getLocation();
        Location to = target.getLocation();
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        double length = Math.hypot(dx, dz);
        double dirX = length < 0.01 ? 0 : dx / length;
        double dirZ = length < 0.01 ? 1 : dz / length;
        if (attack.shape() != Shape.MARKS) {
            return List.of(area(attack, attack.atTarget() ? to : from, dirX, dirZ));
        }
        List<AttackArea> marks = reachable.stream()
                .filter(player -> fights(player) && mob.getWorld().equals(player.getWorld())
                        && player.getLocation().distance(from) <= attack.maxRange())
                .sorted(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(from)))
                .limit(Math.max(1, attack.maxMarks()))
                .map(player -> area(attack, player.getLocation(), dirX, dirZ)).collect(Collectors.toCollection(ArrayList::new));
        if (marks.isEmpty()) {
            marks.add(area(attack, to, dirX, dirZ));
        }
        for (int i = 0; i < attack.scatter(); i++) {
            double turn = random.getAsDouble() * 2 * Math.PI;
            double away = Math.sqrt(random.getAsDouble()) * SCATTER * attack.size();
            marks.add(area(attack, to.clone().add(Math.cos(turn) * away, 0, Math.sin(turn) * away), dirX, dirZ));
        }
        return marks;
    }

    private static AttackArea area(AttackDefinition attack, Location at, double dirX, double dirZ) {
        return new AttackArea(attack.shape(), at.getX(), at.getY(), at.getZ(), dirX, dirZ, attack.size(),
                attack.width(), attack.angle(), attack.inner());
    }

    private static float yaw(AttackArea area) {
        return (float) Math.toDegrees(Math.atan2(-area.dirX(), area.dirZ()));
    }

    private static void draw(Swing swing) {

        Particle particle = OverhaulActions.particle(swing.attack().particle());
        if (particle == null) {
            return;
        }
        for (AttackArea area : swing.areas()) {
            for (double[] point : area.outline(Math.clamp((int) (area.size() * 8), 16, 64))) {
                swing.mob().getWorld().spawnParticle(particle, point[0], area.y() + 0.2, point[1], 1, 0, 0, 0, 0);
            }
        }
    }

    /** Clavado en el sitio. El modificador no se guarda con la criatura: si se descarga a medias, no queda parada. */
    private static void still(LivingEntity mob, boolean on) {

        AttributeInstance speed = VariantApplier.instance(mob, "movement_speed");
        if (speed == null) {
            return;
        }
        speed.removeModifier(STILL);
        if (on) {
            speed.addTransientModifier(new AttributeModifier(STILL, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
    }

}
