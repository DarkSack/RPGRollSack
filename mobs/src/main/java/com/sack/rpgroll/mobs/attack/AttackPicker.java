package com.sack.rpgroll.mobs.attack;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/** Elige el siguiente ataque: por peso y según el momento, entre los que llegan y no descansan, y no tres veces seguidas el mismo. */
public final class AttackPicker {

    private AttackPicker() {
    }

    /** @param weights pesos de la fase; sustituyen a los del ataque, y 0 lo quita */
    public static Optional<AttackDefinition> pick(List<AttackDefinition> attacks, Map<String, Double> weights,
            double distance, Predicate<String> onCooldown, List<String> lastTwo, Moment moment,
            DoubleSupplier random) {

        ToDoubleFunction<AttackDefinition> weight = attack -> weights.getOrDefault(attack.id(), attack.weight())
                * moment.factor(attack);
        List<AttackDefinition> pool = attacks.stream()
                .filter(attack -> weight.applyAsDouble(attack) > 0 && !onCooldown.test(attack.id())
                        && distance >= attack.minRange() && distance <= attack.maxRange())
                .toList();
        if (pool.size() > 1 && lastTwo.size() == 2 && lastTwo.getFirst().equals(lastTwo.getLast())) {
            pool = pool.stream().filter(attack -> !attack.id().equals(lastTwo.getFirst())).toList();
        }
        double roll = random.getAsDouble() * pool.stream().mapToDouble(weight).sum();
        for (AttackDefinition attack : pool) {
            roll -= weight.applyAsDouble(attack);
            if (roll < 0) {
                return Optional.of(attack);
            }
        }
        return pool.isEmpty() ? Optional.empty() : Optional.of(pool.getLast());
    }

}
