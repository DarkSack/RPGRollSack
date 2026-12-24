package com.sack.rpgroll.mobs.attack;

import com.sack.rpgroll.mobs.ai.Vec;
import com.sack.rpgroll.mobs.attack.AttackDefinition.Shape;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Cómo está la pelea al elegir ataque: hace más probables los que vienen bien.
 *
 * @param distances a qué distancia está cada jugador al que puede alcanzar
 */
public record Moment(Set<Fact> facts, List<Double> distances) {

    public enum Fact {
        /** Dos o más al alcance de ese ataque. */
        CROWD,
        /** Pelea con uno solo. */
        ALONE,
        CLOSE, FAR,
        /** Lleva un rato lejos: dispara y no se acerca. */
        KITING,
        /** Su objetivo lleva dos segundos sin moverse. */
        STILL,
        /** Come o bebe. */
        HEALING,
        SHIELD,
        /** Está a su espalda. */
        BEHIND,
        /** Le queda poca vida. */
        WEAK,
        /** Está subido donde no llega andando. */
        UNREACHABLE
    }

    public static final Moment NONE = new Moment(Set.of(), List.of());

    private static final double SUITS = 2;
    private static final Map<Shape, Fact> BY_SHAPE = Map.of(Shape.CIRCLE, Fact.CROWD, Shape.RING, Fact.CROWD,
            Shape.LINE, Fact.FAR, Shape.CONE, Fact.CLOSE, Shape.MARKS, Fact.UNREACHABLE,
            Shape.SAFE, Fact.CROWD);
    private static final Set<Shape> ANYWHERE = EnumSet.of(Shape.MARKS, Shape.SAFE);

    /** Los nombres que valen en {@code when:}. */
    public static Set<String> known() {
        Set<String> names = new TreeSet<>();
        Arrays.stream(Fact.values()).forEach(fact -> names.add(fact.name().toLowerCase(Locale.ROOT)));
        return names;
    }

    static Moment of(LivingEntity boss, LivingEntity target, Collection<? extends Player> reachable, boolean still,
            boolean kiting) {
        return of(boss, boss.getLocation(), target, reachable, still, kiting);
    }

    /** @param from desde dónde pelea: volando, el suelo de debajo */
    static Moment of(LivingEntity boss, Location from, LivingEntity target, Collection<? extends Player> reachable,
            boolean still, boolean kiting) {

        Location at = target.getLocation();
        List<Double> distances = reachable.stream().filter(player -> AttackRunner.fights(player)
                        && boss.getWorld().equals(player.getWorld()))
                .map(player -> player.getLocation().distance(from)).toList();
        double distance = at.distance(from);
        Set<Fact> facts = EnumSet.noneOf(Fact.class);
        add(facts, Fact.ALONE, distances.size() == 1);
        add(facts, Fact.CLOSE, distance <= 4);
        add(facts, Fact.FAR, distance >= 8);
        add(facts, Fact.STILL, still);
        add(facts, Fact.KITING, kiting);
        add(facts, Fact.UNREACHABLE, at.getY() - from.getY() > 2.5);
        add(facts, Fact.BEHIND, !new Vec(from.getX(), from.getY(), from.getZ()).faces(from.getYaw(),
                new Vec(at.getX(), at.getY(), at.getZ()), 200));
        var health = VariantApplier.instance(target, "max_health");
        add(facts, Fact.WEAK, health != null && target.getHealth() <= health.getValue() * 0.3);
        if (target instanceof Player player) {
            add(facts, Fact.SHIELD, player.isBlocking());
        }
        add(facts, Fact.HEALING, heals(target));
        return new Moment(facts, distances);
    }

    /** ¿Está comiendo o bebiendo? */
    static boolean heals(LivingEntity target) {
        if (!(target instanceof Player player) || !player.isHandRaised()) {
            return false;
        }
        Material used = player.getInventory().getItem(player.getHandRaised()).getType();
        return used == Material.POTION || used.isEdible();
    }

    private static void add(Set<Fact> facts, Fact fact, boolean holds) {
        if (holds) {
            facts.add(fact);
        }
    }

    /** Por cuánto se multiplica el peso de ese ataque ahora. */
    public double factor(AttackDefinition attack) {
        boolean fromBoss = !attack.atTarget() && !ANYWHERE.contains(attack.shape());
        if (fromBoss && facts.contains(Fact.UNREACHABLE) && !attack.when().containsKey("unreachable")) {
            return 0;
        }
        if (attack.when().isEmpty()) {
            return holds(BY_SHAPE.get(attack.shape()), attack) ? SUITS : 1;
        }
        double factor = 1;
        for (Fact fact : Fact.values()) {
            Double times = attack.when().get(fact.name().toLowerCase(Locale.ROOT));
            if (times != null && holds(fact, attack)) {
                factor *= times;
            }
        }
        return factor;
    }

    private boolean holds(Fact fact, AttackDefinition attack) {
        if (fact != Fact.CROWD) {
            return facts.contains(fact);
        }
        double reach = attack.atTarget() || ANYWHERE.contains(attack.shape()) ? attack.maxRange() : attack.size();
        return distances.stream().filter(distance -> distance <= reach).count() >= 2;
    }

}
