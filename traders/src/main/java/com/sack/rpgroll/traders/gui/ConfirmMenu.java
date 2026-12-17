package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.currency.CurrencyResult;
import com.sack.rpgroll.traders.item.PlayerTradeInventory;
import com.sack.rpgroll.traders.item.TradeInventory;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.pricing.PriceCalculator;
import com.sack.rpgroll.traders.pricing.Quote;
import com.sack.rpgroll.traders.stock.StockKey;
import com.sack.rpgroll.traders.trade.OfferState;
import com.sack.rpgroll.traders.trade.OfferView;
import com.sack.rpgroll.traders.trade.TradeOutcome;
import com.sack.rpgroll.traders.trade.TradeRequest;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cantidad (1, 8, 64 o el máximo) y confirmación. Al elegir cantidad pide un presupuesto y aparta el stock; al
 * confirmar ejecuta el intercambio con ese presupuesto. Cerrarla suelta la reserva (SessionListener).
 */
public final class ConfirmMenu extends InventoryGUI {

    static final int OFFER = 4;
    static final int ONE = 10;
    static final int EIGHT = 11;
    static final int SIXTY_FOUR = 12;
    static final int MAX = 13;
    static final int CONFIRM = 15;
    static final int CANCEL = 16;

    /** Inventario de la confirmación abierta de cada jugador, para soltar la reserva solo al cerrar esta. */
    private static final Map<UUID, Inventory> OPEN = new ConcurrentHashMap<>();

    private final TradersServices s;
    private final TraderDef trader;
    private final TradeDef trade;
    private int times = 1;
    private Quote quote;
    private boolean reserved;

    public ConfirmMenu(Player player, TradersServices s, TraderDef trader, TradeDef trade) {
        super(player, s.lang().component("confirm.title", "trader", trader.displayName()), 27);
        this.s = s;
        this.trader = trader;
        this.trade = trade;
    }

    /** ¿Es {@code inventory} la confirmación abierta del jugador? La olvida si lo es. */
    public static boolean closed(UUID player, Inventory inventory) {
        return OPEN.remove(player, inventory);
    }

    public static void forget(UUID player) {
        OPEN.remove(player);
    }

    @Override
    public void open() {
        select(1);
        super.open();
        OPEN.put(player.getUniqueId(), inventory);
    }

    private StockKey key() {
        return StockKey.of(trader.stock().scope(), trader.id(), player.getUniqueId());
    }

    /** Elige cuántas veces: nuevo presupuesto y nueva reserva. */
    void select(int wanted) {
        times = Math.max(1, wanted);
        OptionalDouble price = PriceCalculator.price(trade);
        quote = s.quotes().issue(player.getUniqueId(), trader.id(), trade.id(), times, price.orElse(0));
        reserved = s.stock().reserve(key(), trader, trade, player.getUniqueId(), times).isPresent();
    }

    /** Cuántas veces se puede: lo que queda, lo que lleva encima y el dinero, hasta 64. */
    private int maxTimes() {
        UUID id = player.getUniqueId();
        long max = Math.min(64, s.stock().remaining(key(), trader, trade, id));
        TradeInventory inv = new PlayerTradeInventory(player, s.matcher());
        for (ItemStackDef c : trade.costs()) {
            max = Math.min(max, inv.count(c.ref()) / c.amount());
        }
        OptionalDouble price = PriceCalculator.price(trade);
        if (trade.direction() == Direction.SELL_TO_PLAYER && price.isPresent() && price.getAsDouble() > 0) {
            for (long n = max; n > 0; n--) {
                CurrencyResult funds = s.currency().get().check(id, trade.price().currency(), price.getAsDouble() * n);
                if (funds == CurrencyResult.SUCCESS) {
                    return (int) n;
                }
                if (funds != CurrencyResult.INSUFFICIENT_FUNDS) {
                    break;
                }
            }
            return 1;
        }
        return (int) Math.max(1, max);
    }

    @Override
    public void build() {
        clear();
        OfferView offer = new OfferView(trade, OfferState.AVAILABLE, PriceCalculator.price(trade), 0, Optional.empty());
        List<Component> lore = new ArrayList<>(MenuIcons.terms(s, offer, times));
        lore.add(s.lang().component("confirm.times", "times", times));
        if (!reserved) {
            lore.add(s.lang().component("confirm.no_stock"));
        }
        setItem(OFFER, MenuIcons.withLore(MenuIcons.offerItem(s, trade), lore));
        setItem(ONE, MenuIcons.icon(Material.PAPER, s.lang().component("confirm.amount", "times", 1), List.of()));
        setItem(EIGHT, MenuIcons.icon(Material.PAPER, s.lang().component("confirm.amount", "times", 8), List.of()));
        setItem(SIXTY_FOUR, MenuIcons.icon(Material.PAPER, s.lang().component("confirm.amount", "times", 64),
                List.of()));
        setItem(MAX, MenuIcons.icon(Material.BOOK, s.lang().component("confirm.max"), List.of()));
        setItem(CONFIRM, MenuIcons.icon(Material.LIME_CONCRETE, s.lang().component("confirm.confirm"), List.of()));
        setItem(CANCEL, MenuIcons.icon(Material.RED_CONCRETE, s.lang().component("confirm.cancel"), List.of()));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        switch (event.getRawSlot()) {
            case ONE -> rebuild(1);
            case EIGHT -> rebuild(8);
            case SIXTY_FOUR -> rebuild(64);
            case MAX -> rebuild(maxTimes());
            case CONFIRM -> confirm();
            case CANCEL -> back();
            default -> {
            }
        }
    }

    private void rebuild(int wanted) {
        select(wanted);
        build();
    }

    private void confirm() {
        if (quote == null) {
            return;
        }
        UUID id = quote.id();
        quote = null;
        TradeOutcome outcome = s.transactions().execute(new TradeRequest(player.getUniqueId(), trader, trade, id,
                new PlayerTradeInventory(player, s.matcher())));
        s.lang().send(player, "outcome." + outcome.name().toLowerCase(Locale.ROOT));
        if (outcome == TradeOutcome.PRICE_CHANGED || outcome == TradeOutcome.QUOTE_INVALID) {
            rebuild(times);
        } else {
            back();
        }
    }

    private void back() {
        OPEN.remove(player.getUniqueId());
        s.stock().release(player.getUniqueId());
        new ShopMenu(player, s, trader, 0).open();
    }
}
