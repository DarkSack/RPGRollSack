package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.traders.contract.ContractService;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.Customer;
import com.sack.rpgroll.traders.storage.TradeTotal;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Cuánto dinero movió cada intercambio en los últimos días. Solo informa. */
public final class MonitorMenu extends PagedMenu<TradeTotal> {

    static final String ID = "monitor";
    static final int SUMMARY = 47;
    private static final Duration PERIOD = Duration.ofDays(7);

    private final List<TradeTotal> totals;

    private MonitorMenu(Player player, TradersServices s, List<TradeTotal> totals) {
        super(player, s, ID, s.lang().component("monitor.title", "days", PERIOD.toDays()), 0);
        this.totals = totals.stream().sorted(Comparator.comparingDouble((TradeTotal t) -> t.charged() + t.paid())
                .thenComparingInt(TradeTotal::deals).reversed()).toList();
    }

    /** Lo abre cuando la base de datos contesta. */
    static void show(Player player, TradersServices s) {
        s.whenLoaded(s.store().totals(System.currentTimeMillis() - PERIOD.toMillis()), player, totals -> {
            if (player.isConnected()) {
                new MonitorMenu(player, s, totals).open();
            }
        });
    }

    @Override
    List<TradeTotal> entries() {
        return totals;
    }

    @Override
    ItemStack icon(TradeTotal t) {
        List<Component> lore = new ArrayList<>();
        lore.add(s.lang().component("history.with", "trader", HistoryMenu.with(s, t.trader())));
        boolean contract = t.trader().startsWith(ContractService.JOURNAL_PREFIX);
        TradeDef trade = contract ? null : s.registry().trade(t.trade()).orElse(null);
        if (trade != null && trade.price() != null) {
            s.registry().any(t.trader()).ifPresent(trader -> price(lore, trader, trade));
        }
        lore.add(s.lang().component("monitor.deals", "count", t.deals()));
        if (t.charged() > 0) {
            lore.add(s.lang().component("monitor.charged", "money", money(t.currency(), t.charged())));
        }
        if (t.paid() > 0) {
            lore.add(s.lang().component("monitor.paid", "money", money(t.currency(), t.paid())));
        }
        return contract ? HistoryMenu.contract(s, t.trade(), lore)
                : trade == null ? MenuIcons.icon(Material.PAPER, Component.text(t.trade()), lore)
                : MenuIcons.withLore(MenuIcons.offerItem(s, trade), lore);
    }

    private void price(List<Component> lore, TraderDef trader, TradeDef trade) {
        String currency = trade.price().currency();
        lore.add(s.lang().component("monitor.base", "money", money(currency, trade.price().base())));
        // Sin el descuento de quien mira: el precio que ve un desconocido.
        s.pricing().price(new TraderVisit(trader, null), trade, new Customer(player.getUniqueId(), 0, player.getLocation()))
                .ifPresent(p -> lore.add(s.lang().component("monitor.price", "money", money(currency, p))));
        lore.add(trade.price().market() != null
                ? s.lang().component("editor.price_market", "product", trade.price().market())
                : s.lang().component("monitor.pressure", "percent",
                TradersServices.number(100 * s.demand().pressure(trader.id(), trade.id()))));
    }

    private String money(String currency, double amount) {
        return s.currency().get().format(currency, amount);
    }

    @Override
    String empty() {
        return "monitor.empty";
    }

    @Override
    void clicked(TradeTotal total) {
    }

    @Override
    void back() {
        new AdminMenu(player, s, 0).open();
    }

    @Override
    void extras() {
        Map<String, TradeTotal> sums = new TreeMap<>();
        for (TradeTotal t : totals) {
            if (t.charged() > 0 || t.paid() > 0) {
                sums.merge(s.currency().get().id(t.currency()), t, (a, b) -> new TradeTotal(a.trader(), a.trade(),
                        a.currency(), a.deals() + b.deals(), a.charged() + b.charged(), a.paid() + b.paid()));
            }
        }
        setItem(SUMMARY, Edits.button(Material.GOLD_INGOT, s.lang().component("monitor.summary"),
                sums.values().stream().map(t -> s.lang().component("monitor.summary_line",
                        "charged", money(t.currency(), t.charged()), "paid", money(t.currency(), t.paid()),
                        "difference", money(t.currency(), t.charged() - t.paid()))).toArray(Component[]::new)));
    }
}
