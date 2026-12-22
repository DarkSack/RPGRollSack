package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.trade.OfferState;
import com.sack.rpgroll.traders.trade.PriceCompare;
import com.sack.rpgroll.traders.trade.PriceCompare.Row;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** El mismo producto en los comerciantes que conoce el jugador, el mejor trato primero. */
final class CompareMenu extends PagedMenu<Row> {

    static final String ID = "compare";

    private final ItemRef product;
    private final Direction direction;
    private final TraderVisit here;
    private final Runnable back;

    /** @param here la tienda desde la que se compara, con su stock; null = desde el catálogo */
    CompareMenu(Player player, TradersServices s, ItemRef product, Direction direction, TraderVisit here, Runnable back) {
        super(player, s, ID, s.lang().component("compare.title"), 0);
        this.product = product;
        this.direction = direction;
        this.here = here;
        this.back = back;
    }

    @Override
    List<Row> entries() {
        List<TraderDef> traders = new ArrayList<>(s.known(player.getUniqueId()));
        if (here != null && !traders.contains(here.trader())) {
            traders.add(here.trader());
        }
        return PriceCompare.rows(product, direction, traders, t -> s.engine().offers(s.customer(player, t),
                here != null && here.trader().equals(t) ? here : new TraderVisit(t, null)), s.currency().get()::id);
    }

    @Override
    ItemStack icon(Row row) {
        List<Component> lore = new ArrayList<>(MenuIcons.terms(s, row.offer(), 1));
        row.perUnit().ifPresent(price -> lore.add(s.lang().component("compare.per_unit", "price",
                s.currency().get().format(row.offer().trade().price().currency(), Math.round(price * 100) / 100.0))));
        MenuIcons.state(s, row.trader(), row.offer(), lore);
        Component name = MenuIcons.name(row.trader());
        return row.offer().state() == OfferState.AVAILABLE
                ? MenuIcons.named(MenuIcons.offerItem(s, row.offer().trade()), name, lore)
                : MenuIcons.icon(Material.GRAY_DYE, name, lore);
    }

    @Override
    String empty() {
        return "compare.empty";
    }

    @Override
    void clicked(Row row) {
    }

    @Override
    void back() {
        back.run();
    }
}
