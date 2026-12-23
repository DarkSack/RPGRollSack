package com.sack.rpgroll.mobs.ai;

import com.sack.rpgroll.common.command.Senders;
import com.sack.rpgroll.common.lang.LangManager;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;

/** {@code /mobadmin ai}: qué está pensando cada criatura de alrededor. */
public final class AiCommand {

    private static final double RANGE = 32;
    private static final int LINES = 12;

    private final AiService ai;
    private final LangManager lang;

    public AiCommand(AiService ai, LangManager lang) {
        this.ai = ai;
        this.lang = lang;
    }

    public void show(CommandSender sender) {

        lang.send(sender, "ai.header", "count", ai.count(), "ms", String.format(java.util.Locale.ROOT, "%.3f",
                ai.averageMillis()));
        if (!(Senders.asPlayer(sender) instanceof Player player)) {
            return;
        }
        List<Mob> near = player.getNearbyEntities(RANGE, RANGE, RANGE).stream().filter(Mob.class::isInstance)
                .map(Mob.class::cast).filter(ai::leads).sorted(Comparator.comparingDouble(mob ->
                        mob.getLocation().distanceSquared(player.getLocation()))).limit(LINES).toList();
        if (near.isEmpty()) {
            lang.send(sender, "ai.nobody", "range", (int) RANGE);
        }
        for (Mob mob : near) {
            ai.report(mob).ifPresent(report -> lang.send(sender, "ai.entry",
                    "type", mob.getType().getKey().getKey(), "profile", report.profile(),
                    "mode", lang.raw("ai.mode." + report.mode().name().toLowerCase(java.util.Locale.ROOT)),
                    "target", report.target(), "distance", Math.round(mob.getLocation().distance(player.getLocation()))));
        }
    }

}
