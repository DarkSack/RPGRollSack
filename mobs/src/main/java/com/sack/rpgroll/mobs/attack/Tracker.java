package com.sack.rpgroll.mobs.attack;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Cómo se mueve cada jugador, para apuntar a donde estará. El servidor no sabe la velocidad de quien anda. */
public final class Tracker {

    /** Lo que se mira hacia atrás: menos tiembla, y más tarda en notar un cambio de dirección. */
    private static final long WINDOW = 1000;
    /** Bloques por segundo. Más rápido es un teletransporte, un élitro o un empujón. */
    private static final double FASTEST = 12;
    /** Lo más lejos de donde está que se le apunta. */
    static final double FARTHEST = 4;

    private record Step(Location at, long when) {
    }

    private final Map<UUID, Deque<Step>> steps = new HashMap<>();

    void look(Collection<? extends Player> players, long now) {
        steps.keySet().removeIf(id -> players.stream().noneMatch(player -> player.getUniqueId().equals(id)));
        for (Player player : players) {
            Deque<Step> seen = steps.computeIfAbsent(player.getUniqueId(), id -> new ArrayDeque<>());
            if (!seen.isEmpty() && seen.getLast().when() == now) {
                continue;
            }
            Step step = new Step(player.getLocation().clone(), now);
            if (!seen.isEmpty() && jumped(seen.getLast(), step)) {
                seen.clear();
            }
            seen.addLast(step);
            while (seen.size() > 2 && now - seen.getFirst().when() > WINDOW) {
                seen.removeFirst();
            }
        }
    }

    /** Lo de antes de un teletransporte no dice hacia dónde va. */
    private static boolean jumped(Step from, Step to) {
        if (from.at().getWorld() == null || !from.at().getWorld().equals(to.at().getWorld())) {
            return true;
        }
        double away = Math.hypot(to.at().getX() - from.at().getX(), to.at().getZ() - from.at().getZ());
        return away > FASTEST * (to.when() - from.when()) / 1000.0;
    }

    /** Dónde estará dentro de {@code seconds} si sigue igual, a la altura de ahora. */
    Location ahead(Player player, double seconds) {

        Location at = player.getLocation().clone();
        Deque<Step> seen = steps.get(player.getUniqueId());
        if (seen == null || seen.size() < 2 || seconds <= 0) {
            return at;
        }
        Step first = seen.getFirst();
        Step last = seen.getLast();
        double time = (last.when() - first.when()) / 1000.0;
        if (time <= 0 || !first.at().getWorld().equals(at.getWorld())) {
            return at;
        }
        double dx = (last.at().getX() - first.at().getX()) / time;
        double dz = (last.at().getZ() - first.at().getZ()) / time;
        double speed = Math.hypot(dx, dz);
        if (speed < 0.5) {
            return at;
        }
        double away = Math.min(FARTHEST, speed * seconds) / speed;
        return at.add(dx * away, 0, dz * away);
    }

}
