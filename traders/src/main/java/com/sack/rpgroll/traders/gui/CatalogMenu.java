package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.reputation.Target;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Los comerciantes a cuya tienda ha entrado el jugador. Clic: lo que ofrece. */
public final class CatalogMenu extends PagedMenu<TraderDef> {

    static final String ID = "catalog";

    public CatalogMenu(Player player, TradersServices s, int page) {
        super(player, s, ID, s.lang().component("catalog.title"), page);
    }

    @Override
    List<TraderDef> entries() {
        return s.known(player.getUniqueId());
    }

    @Override
    ItemStack icon(TraderDef trader) {
        List<Component> lore = new ArrayList<>();
        lore.add(s.lang().component("shop.reputation", "level",
                s.reputation().level(player.getUniqueId(), Target.trader(trader.id())).name()));
        if (s.reputation().closed(player.getUniqueId(), trader)) {
            lore.add(s.lang().component("shop.hostile"));
        }
        lore.add(s.lang().component("catalog.click"));
        return MenuIcons.trader(s, trader, lore);
    }

    @Override
    String empty() {
        return "catalog.empty";
    }

    @Override
    void clicked(TraderDef trader) {
        new OffersMenu(player, s, trader).open();
    }

    @Override
    void back() {
        new HubMenu(player, s).open();
    }
}
