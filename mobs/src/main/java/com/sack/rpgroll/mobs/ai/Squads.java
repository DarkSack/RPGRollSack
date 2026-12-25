package com.sack.rpgroll.mobs.ai;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Reparte los turnos entre las que atacan a la misma persona. */
public final class Squads {

    /** Más lejos que esto no gasta turno: que se acerque. */
    private static final double NEAR = 9;

    /** @param angle en qué parte del círculo espera, en grados */
    public record Turn(boolean attacks, double angle) {
        public static final Turn ALONE = new Turn(true, 0);
    }

    public record Fighter(UUID id, double distance) {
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

}
