package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.reputation.ReputationService;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;

/**
 * La entrada a una tienda, se llegue con un clic, un comando o un NPC: saluda, cuenta la visita y abre, o echa al que
 * tiene mala fama. Pasar de página o volver de la confirmación no pasa por aquí.
 */
public final class ShopDoor {

    private final ReputationService reputation;
    private final LangManager lang;
    private final BiConsumer<Player, TraderVisit> open;

    public ShopDoor(ReputationService reputation, LangManager lang, BiConsumer<Player, TraderVisit> open) {
        this.reputation = reputation;
        this.lang = lang;
        this.open = open;
    }

    public void enter(Player player, TraderVisit visit) {
        TraderDef trader = visit.trader();
        if (refuses(player, trader)) {
            return;
        }
        say(player, trader, "greet");
        reputation.greeted(player.getUniqueId(), trader);
        open.accept(player, visit);
    }

    /** ¿Se niega a comerciar con él? Si se niega, se lo dice. */
    public boolean refuses(Player player, TraderDef trader) {
        if (!reputation.closed(player.getUniqueId(), trader)) {
            return false;
        }
        if (!say(player, trader, "hostile")) {
            lang.send(player, "trader.hostile", "trader", trader.displayName());
        }
        return true;
    }

    /** Una frase suya al azar; falso si no tiene ninguna de esas. */
    private boolean say(Player player, TraderDef trader, String kind) {
        List<String> lines = trader.dialogue().getOrDefault(kind, List.of());
        if (lines.isEmpty()) {
            return false;
        }
        lang.send(player, "trader.says", "trader", trader.displayName(), "line",
                lines.get(ThreadLocalRandom.current().nextInt(lines.size())).replace("{player}", player.getName()));
        return true;
    }
}
