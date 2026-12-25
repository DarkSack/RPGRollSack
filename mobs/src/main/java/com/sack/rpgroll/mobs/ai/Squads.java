package com.sack.rpgroll.mobs.ai;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Reparte los turnos entre las que atacan a la misma persona. */
public final class Squads {

    /** Más lejos que esto no gasta turno: que se acerque. */
    private static final double NEAR = 9;

    /** @param angle en qué parte del círculo espera, en grados */
    public record Turn(boolean attacks, double angle) {
        public static final Turn ALONE = new Turn(true, 0);
    }

    /** @param watched la persona atacada la tiene delante */
    public record Fighter(UUID id, double distance, boolean watched) {

        public Fighter(UUID id, double distance) {
            this(id, distance, true);
        }
    }

    private Squads() {
    }

    /** El turno pasa de una a otra cada {@code turnMillis}; con el mismo reloj, el reparto es siempre el mismo. */
    public static Map<UUID, Turn> turns(List<Fighter> fighters, int attackers, long turnMillis, long now) {

        Map<UUID, Turn> turns = new HashMap<>();
        List<Fighter> near = fighters.stream().filter(fighter -> fighter.distance() <= NEAR)
                .sorted(Comparator.comparing(Fighter::id)).toList();
        fighters.forEach(fighter -> turns.put(fighter.id(), Turn.ALONE));
        long first = now / turnMillis * attackers;
        for (int i = 0; i < near.size(); i++) {
            boolean attacks = near.size() <= attackers || Math.floorMod(i - first, near.size()) < attackers;
            turns.put(near.get(i).id(), new Turn(attacks, 360.0 * i / near.size()));
        }
        return turns;
    }

    /**
     * El reparto alrededor de una persona cuando se aprovecha a quién mira: una de frente y otra por donde no ve. Recuerda
     * a quién le tocó, para que nadie se quede sin turno.
     */
    static final class Shift {

        private final Set<UUID> attacking = new HashSet<>();
        private final Map<UUID, Long> last = new HashMap<>();
        private long since = Long.MIN_VALUE / 2;

        Map<UUID, Turn> turns(List<Fighter> fighters, int attackers, long turnMillis, long now) {

            Map<UUID, Turn> turns = new HashMap<>();
            fighters.forEach(fighter -> turns.put(fighter.id(), Turn.ALONE));
            last.keySet().retainAll(turns.keySet());
            List<Fighter> near = fighters.stream().filter(fighter -> fighter.distance() <= NEAR)
                    .sorted(Comparator.comparing(Fighter::id)).toList();
            attacking.retainAll(near.stream().map(Fighter::id).toList());

            Set<UUID> rested = Set.of();
            if (now - since >= turnMillis) {
                rested = Set.copyOf(attacking);
                attacking.clear();
                since = now;
            }
            while (attacking.size() < Math.min(attackers, near.size())) {
                UUID next = next(near, rested, attackers);
                attacking.add(next);
                last.put(next, now);
            }
            for (int i = 0; i < near.size(); i++) {
                UUID id = near.get(i).id();
                turns.put(id, new Turn(attacking.contains(id), 360.0 * i / near.size()));
            }
            return turns;
        }

        /** La que más lleva esperando, y mejor si compensa: tantas de frente como por donde no mira. */
        private UUID next(List<Fighter> near, Set<UUID> rested, int attackers) {
            long front = near.stream().filter(fighter -> attacking.contains(fighter.id()) && fighter.watched()).count();
            boolean watched = front <= attacking.size() - front;
            return near.stream().filter(fighter -> !attacking.contains(fighter.id()))
                    .min(Comparator.comparing((Fighter fighter) -> rested.contains(fighter.id()))
                            .thenComparing(fighter -> attackers > 1 && fighter.watched() != watched)
                            .thenComparing(fighter -> last.getOrDefault(fighter.id(), Long.MIN_VALUE)))
                    .orElseThrow().id();
        }
    }

}
