package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.Customer;
import com.sack.rpgroll.traders.trade.TradeNeed;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Los intercambios que piden algo, de los comerciantes que conoce: los que ya puede hacer y lo que falta para el resto. */
final class UnlockedMenu extends PagedMenu<UnlockedMenu.Entry> {

    static final String ID = "unlocked";

    record Entry(TraderDef trader, TradeDef trade, List<TradeNeed> missing) {
    }

    UnlockedMenu(Player player, TradersServices s, int page) {
        super(player, s, ID, s.lang().component("unlocked.title"), page);
    }

    @Override
    List<Entry> entries() {
        List<Entry> out = new ArrayList<>();
        Customer customer = new Customer(player.getUniqueId(), 0, player.getLocation());
        for (TraderDef trader : s.known(player.getUniqueId())) {
            Stream.concat(s.registry().tradesOf(trader).stream(), s.registry().poolOf(trader).stream()).distinct()
                    .filter(t -> !t.requires().equals(Requirement.NONE))
                    .map(t -> new Entry(trader, t, s.engine().missing(new TraderVisit(trader, null), t, customer)))
                    .filter(e -> e.missing().isEmpty() || e.trade().kind() != TradeKind.UNLOCKABLE)
                    .forEach(out::add);
        }
        return out;
    }

    @Override
    ItemStack icon(Entry e) {
        List<Component> lore = new ArrayList<>();
        lore.add(s.lang().component("history.with", "trader", e.trader().displayName()));
        ItemStack item = MenuIcons.offerItem(s, e.trade());
        if (e.missing().isEmpty()) {
            lore.add(s.lang().component("unlocked.open"));
            return MenuIcons.withLore(item, lore);
        }
        e.missing().forEach(need -> lore.add(MenuIcons.need(s, e.trader(), need)));
        return MenuIcons.icon(Material.GRAY_DYE, item.effectiveName(), lore);
    }

    @Override
    String empty() {
        return "unlocked.empty";
    }

    @Override
    void clicked(Entry entry) {
    }

    @Override
    void back() {
        new HubMenu(player, s).open();
    }
}
