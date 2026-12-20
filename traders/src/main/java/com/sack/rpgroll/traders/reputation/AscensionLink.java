package com.sack.rpgroll.traders.reputation;

import com.sack.rpgroll.ascension.AscensionPlugin;
import com.sack.rpgroll.ascension.deferred.FactionManager;
import com.sack.rpgroll.ascension.engine.FactionEngine;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.UUID;
import java.util.function.Function;

/** La única clase que nombra a RPGRoll-Ascension: sin él instalado no se carga. */
public final class AscensionLink implements FactionLink {

    private final FactionEngine engine;
    private final FactionManager factions;
    private final Function<UUID, Player> online;

    AscensionLink(FactionEngine engine, FactionManager factions, Function<UUID, Player> online) {
        this.engine = engine;
        this.factions = factions;
        this.online = online;
    }

    public static FactionLink of(Plugin ascension) {
        AscensionPlugin plugin = (AscensionPlugin) ascension;
        return new AscensionLink(plugin.getProgressService().factions(), plugin.getFactionManager(),
                plugin.getServer()::getPlayer);
    }

    @Override
    public boolean exists(String faction) {
        return factions.exists(faction);
    }

    @Override
    public void add(UUID player, String faction, int points) {
        Player p = online.apply(player);
        if (p != null && points != 0) {
            engine.addReputation(p, faction, points);
        }
    }
}
