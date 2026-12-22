package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.stall.Shops;
import com.sack.rpgroll.traders.stall.Shops.Line;
import com.sack.rpgroll.traders.stall.Shops.Result;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** Cuánto comprar de una línea de un puesto. Compra al precio que se está viendo, o no compra. */
public final class StallBuyMenu extends InventoryGUI {

    static final String ID = "stall_buy";
    static final int ITEM = 4;
    static final int ONE = 10;
    static final int EIGHT = 11;
    static final int SIXTY_FOUR = 12;
    static final int CONFIRM = 15;
    static final int BACK = 16;

    private final TradersServices s;
    private final UUID shop;
    /** Como se enseñó por última vez. */
    private Line line;
    private int times = 1;

    StallBuyMenu(Player player, TradersServices s, UUID shop, Line line) {
        super(player, TradersMenus.skin().title(ID, StallMenu.title(s, shop, "stall.title")), 27);
        this.s = s;
        this.shop = shop;
        this.line = line;
    }

    private Shops shops() {
        return s.stalls().shops();
    }

    @Override
    public void build() {
        clear();
        setItem(ITEM, MenuIcons.withLore(line.item(), List.of(s.lang().component("confirm.times", "times", times),
                s.lang().component("shop.price_pay", "price", shops().price(shop, line.price() * times)))));
        button(ONE, Material.PAPER, s.lang().component("confirm.amount", "times", 1));
        button(EIGHT, Material.PAPER, s.lang().component("confirm.amount", "times", 8));
        button(SIXTY_FOUR, Material.PAPER, s.lang().component("confirm.amount", "times", 64));
        button(CONFIRM, Material.LIME_CONCRETE, s.lang().component("confirm.confirm"));
        button(BACK, Material.RED_CONCRETE, s.lang().component("confirm.cancel"));
    }

    private void button(int slot, Material material, Component name) {
        setItem(slot, TradersMenus.skin().button(MenuIcons.icon(material, name, List.of())));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        switch (event.getRawSlot()) {
            case ONE -> select(1);
            case EIGHT -> select(8);
            case SIXTY_FOUR -> select(64);
            // Siempre de vuelta a la lista: en este menú, el segundo clic de un doble clic compraría otra vez, o aceptaría el
            // precio nuevo sin leerlo.
            case CONFIRM -> back(shops().buy(player, shop, line.handle(), line.price(), times));
            case BACK -> new StallMenu(player, s, shop).open();
            default -> {
            }
        }
    }

    /** La línea como está ahora, y como mucho lo que le queda. */
    private void select(int wanted) {
        Optional<Line> now = shops().shop(shop).flatMap(x -> x.lines().stream().filter(l -> l.handle().equals(line.handle()))
                .findFirst());
        if (now.isEmpty() || now.get().stock() == 0) {
            back(now.isEmpty() ? Result.GONE : Result.OUT_OF_STOCK);
            return;
        }
        line = now.get();
        times = line.stock() < 0 ? wanted : Math.min(wanted, line.stock());
        build();
    }

    private void back(Result result) {
        s.lang().send(player, "stall.result." + result.name().toLowerCase(Locale.ROOT));
        new StallMenu(player, s, shop).open();
    }
}
