package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.trade.OfferView;
import com.sack.rpgroll.traders.trade.PriceCompare;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Lo que ofrece ahora un comerciante, visto desde lejos: no se compra aquí. Clic: comparar su precio. */
final class OffersMenu extends PagedMenu<OfferView> {

    static final String ID = "offers";

    private final TraderDef trader;

    OffersMenu(Player player, TradersServices s, TraderDef trader) {
        super(player, s, ID, MenuIcons.title(s, "shop.title", trader), 0);
        this.trader = trader;
    }

    @Override
    List<OfferView> entries() {
        return s.engine().offers(s.customer(player, trader), new TraderVisit(trader, null));
    }

    @Override
    ItemStack icon(OfferView offer) {
        return MenuIcons.offer(s, trader, offer, false);
    }

    @Override
    String empty() {
        return "catalog.no_offers";
    }

    @Override
    void clicked(OfferView offer) {
        PriceCompare.product(offer.trade()).ifPresent(product -> new CompareMenu(player, s, product,
                offer.trade().direction(), null, () -> new OffersMenu(player, s, trader).open()).open());
    }

    @Override
    void back() {
        new CatalogMenu(player, s, 0).open();
    }
}
