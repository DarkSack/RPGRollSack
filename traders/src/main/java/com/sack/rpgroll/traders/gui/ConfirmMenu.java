package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.currency.CurrencyResult;
import com.sack.rpgroll.traders.item.OwnItemDef;
import com.sack.rpgroll.traders.item.PlayerTradeInventory;
import com.sack.rpgroll.traders.item.TradeInventory;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.Customer;
import com.sack.rpgroll.traders.pricing.Quote;
import com.sack.rpgroll.traders.trade.OfferState;
import com.sack.rpgroll.traders.trade.OfferView;
import com.sack.rpgroll.traders.trade.PriceCompare;
import com.sack.rpgroll.traders.trade.TradeOutcome;
import com.sack.rpgroll.traders.trade.TradeRequest;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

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

    static final String ID = "confirm";
    static final int OFFER = 4;
    static final int ONE = 10;
    static final int EIGHT = 11;
    static final int SIXTY_FOUR = 12;
    static final int MAX = 13;
    static final int CONFIRM = 15;
    static final int CANCEL = 16;
    static final int COUPON = 20;
    static final int COMPARE = 24;

    /** Inventario de la confirmación abierta de cada jugador, para soltar la reserva solo al cerrar esta. */
    private static final Map<UUID, Inventory> OPEN = new ConcurrentHashMap<>();

    private final TradersServices s;
    private final TraderVisit visit;
    private final TradeDef trade;
    private int times = 1;
    private OptionalDouble price = OptionalDouble.empty();
    private Quote quote;
    private boolean reserved;
    private OwnItemDef coupon;  // el mejor que lleva; null = ninguno que valga aquí
    private boolean useCoupon;

    public ConfirmMenu(Player player, TradersServices s, TraderVisit visit, TradeDef trade) {
        super(player, TradersMenus.skin().title(ID, MenuIcons.title(s, "confirm.title", visit.trader())), 27);
        this.s = s;
        this.visit = visit;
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

    /** Elige cuántas veces: nuevo presupuesto y nueva reserva. */
    void select(int wanted) {
        times = Math.max(1, wanted);
        coupon = trade.price() != null && trade.direction() == Direction.SELL_TO_PLAYER ? s.coupon(player) : null;
        // Si el precio no baja (min igual a max, o ya en su mínimo), el cupón se gastaría por nada: no se ofrece.
        if (coupon != null && s.pricing().price(visit, trade, s.customer(player, visit.trader(), coupon)).orElse(0)
                >= s.pricing().price(visit, trade, s.customer(player, visit.trader(), null)).orElse(0)) {
            coupon = null;
        }
        useCoupon &= coupon != null;
        price = s.pricing().price(visit, trade, customer());
        quote = s.quotes().issue(player.getUniqueId(), visit.trader().id(), trade.id(), times, price.orElse(0));
        reserved = s.stock().reserve(visit, trade, player.getUniqueId(), times).isPresent();
    }

    private Customer customer() {
        return s.customer(player, visit.trader(), useCoupon ? coupon : null);
    }

    /** Cuántas veces se puede: lo que queda, lo que lleva encima y el dinero, hasta 64. */
    private int maxTimes() {
        UUID id = player.getUniqueId();
        long max = Math.min(64, s.stock().remaining(visit, trade, id));
        TradeInventory inv = new PlayerTradeInventory(player, s.matcher());
        for (ItemStackDef c : trade.costs()) {
            max = Math.min(max, inv.count(c.ref()) / c.amount());
        }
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
        OfferView offer = new OfferView(trade, OfferState.AVAILABLE, price, 0, Optional.empty(),
                s.pricing().special(visit.trader(), trade), List.of());
        List<Component> lore = new ArrayList<>(MenuIcons.terms(s, offer, times));
        lore.add(s.lang().component("confirm.times", "times", times));
        if (!reserved) {
            lore.add(s.lang().component("confirm.no_stock"));
        }
        setItem(OFFER, MenuIcons.withLore(MenuIcons.offerItem(s, trade), lore));
        button(ONE, Material.PAPER, s.lang().component("confirm.amount", "times", 1));
        button(EIGHT, Material.PAPER, s.lang().component("confirm.amount", "times", 8));
        button(SIXTY_FOUR, Material.PAPER, s.lang().component("confirm.amount", "times", 64));
        button(MAX, Material.BOOK, s.lang().component("confirm.max"));
        button(CONFIRM, Material.LIME_CONCRETE, s.lang().component("confirm.confirm"));
        button(CANCEL, Material.RED_CONCRETE, s.lang().component("confirm.cancel"));
        if (coupon != null) {
            ItemStack icon = TradersMenus.arrow(MenuIcons.icon(Material.PAPER, s.lang().component("confirm.coupon", "percent",
                    Math.round(coupon.discount() * 100)), List.of(s.lang().component(useCoupon ? "confirm.coupon_used"
                    : "confirm.coupon_use"))), TradersMenus.COUPON);
            setItem(COUPON, useCoupon ? MenuIcons.glow(icon) : icon);
        }
        button(COMPARE, Material.SPYGLASS, s.lang().component("confirm.compare"));
    }

    /** Botón que ya está pintado en el fondo, si lo hay. */
    private void button(int slot, Material material, Component name) {
        setItem(slot, TradersMenus.skin().button(MenuIcons.icon(material, name, List.of())));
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
            case COUPON -> {
                useCoupon = !useCoupon;
                rebuild(times);
            }
            case COMPARE -> compare();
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
        TradeOutcome outcome = s.transactions().execute(new TradeRequest(visit, trade,
                customer(), id, new PlayerTradeInventory(player, s.matcher()), useCoupon ? coupon.ref() : null), done -> {
            if (done < times) {
                s.lang().send(player, "outcome.partial", "done", done, "times", times); // y debajo, por qué no hubo más
            }
        });
        s.lang().send(player, "outcome." + outcome.name().toLowerCase(Locale.ROOT));
        if (outcome == TradeOutcome.PRICE_CHANGED || outcome == TradeOutcome.QUOTE_INVALID) {
            rebuild(times);
        } else {
            back();
        }
    }

    private void compare() {
        PriceCompare.product(trade).ifPresent(product -> {
            leave();
            new CompareMenu(player, s, product, trade.direction(), visit,
                    () -> new ConfirmMenu(player, s, visit, trade).open()).open();
        });
    }

    private void leave() {
        OPEN.remove(player.getUniqueId());
        s.stock().release(player.getUniqueId());
    }

    private void back() {
        leave();
        if (s.reputation().closed(player.getUniqueId(), visit.trader()) || !s.engine().attends(visit, player.getLocation())) {
            close(); // se volvió hostil o se fue con el menú abierto
            return;
        }
        new ShopMenu(player, s, visit, 0).open();
    }
}
