package com.sack.rpgroll.cooking.contest;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.model.Quality;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Anuncia los concursos y da los premios.
 *
 * @param name el nombre de un plato por su id
 */
public record ContestNews(LangManager lang, UnaryOperator<String> name) implements ContestService.Events {

    /** {@code contests.rewards} de config.yml: las órdenes de cada puesto. */
    public static Map<Integer, List<String>> rewards(ConfigurationSection config) {
        Map<Integer, List<String>> out = new HashMap<>();
        ConfigurationSection places = config.getConfigurationSection("contests.rewards");
        if (places != null) {
            places.getKeys(false).stream().filter(k -> k.matches("[1-9]\\d{0,3}")).forEach(k -> out.put(Integer.valueOf(k), places.getStringList(k)));
        }
        return out;
    }

    private void all(String key, Object... args) {
        Bukkit.getOnlinePlayers().forEach(player -> lang.send(player, key, args));
    }

    @Override
    public void started(Contest contest) {
        all("contest.started", "dish", name.apply(contest.dish()));
    }

    @Override
    public void finished(Contest contest) {
        if (contest.ranking().isEmpty()) {
            all("contest.nobody", "dish", name.apply(contest.dish()));
        } else {
            Contest.Entry first = contest.ranking().getFirst();
            all("contest.won", "dish", name.apply(contest.dish()), "player", first.name(), "quality", Quality.at(first.quality()));
        }
    }

    @Override
    public boolean online(UUID player) {
        return Bukkit.getPlayer(player) != null;
    }

    @Override
    public void reward(ContestStore.Prize prize, List<String> commands) {
        Player player = Bukkit.getPlayer(prize.player());
        if (player == null) {
            return;
        }
        for (String command : commands) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.replaceFirst("^/", "").replace("{player}", player.getName())
                    .replace("{dish}", prize.dish()).replace("{place}", String.valueOf(prize.place())).replace("{quality}", String.valueOf(prize.quality())));
        }
        lang.send(player, "contest.prize", "place", prize.place(), "dish", name.apply(prize.dish()));
    }
}
