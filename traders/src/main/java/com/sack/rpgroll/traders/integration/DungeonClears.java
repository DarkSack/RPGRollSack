package com.sack.rpgroll.traders.integration;

import com.sack.rpgroll.traders.listener.GoalListener;

import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Las mazmorras que se completan, para los contratos. RPGRoll-Dungeons no avisa, pero guarda cuándo completó cada jugador
 * cada una: cuando cambia esa fecha, la acaba de completar.
 */
public final class DungeonClears {

    private final Function<UUID, Map<String, Long>> completions;
    private final GoalListener.Progress progress;
    /** Lo último que se vio de cada jugador conectado. */
    private final Map<UUID, Map<String, Long>> seen = new HashMap<>();

    /** @param completions id de mazmorra → cuándo la completó por última vez */
    public DungeonClears(Function<UUID, Map<String, Long>> completions, GoalListener.Progress progress) {
        this.completions = completions;
        this.progress = progress;
    }

    /** La primera vez que se ve a alguien solo se toma nota: lo que ya había completado no cuenta. */
    public void tick(Collection<? extends Player> online) {
        seen.keySet().retainAll(online.stream().map(Player::getUniqueId).collect(Collectors.toSet()));
        for (Player player : online) {
            Map<String, Long> now = Map.copyOf(completions.apply(player.getUniqueId()));
            Map<String, Long> before = seen.put(player.getUniqueId(), now);
            if (before == null || before.equals(now)) {
                continue;
            }
            now.forEach((dungeon, at) -> {
                if (!at.equals(before.get(dungeon))) {
                    progress.add(player, "CLEAR_DUNGEON", Map.of("dungeon", dungeon), 1);
                }
            });
        }
    }
}
