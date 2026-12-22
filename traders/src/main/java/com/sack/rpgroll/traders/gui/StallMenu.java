package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.stall.Shops;
import com.sack.rpgroll.traders.stall.Shops.Line;
import com.sack.rpgroll.traders.stall.Shops.Shop;
import com.sack.rpgroll.traders.stall.Stall;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Lo que vende la tienda de un puesto. Clic: elegir cuánto. */
public final class StallMenu extends InventoryGUI {

    static final String ID = "stall";
    /** Las líneas que admite una tienda de Economy. */
    static final int LINES = 36;
    static final int CLOSE = 49;

    private final TradersServices s;
    private final UUID shop;
    private List<Line> lines = List.of();

    StallMenu(Player player, TradersServices s, UUID shop) {
        super(player, TradersMenus.skin().title(ID, title(s, shop, "stall.title")), 54);
        this.s = s;
        this.shop = shop;
    }

    /** Al pulsar un puesto o a quien lo atiende: su dueño lo arregla y los demás compran. */
    public static void enter(Player player, TradersServices s, Stall stall) {
        if (stall.owner().equals(player.getUniqueId())) {
            new StallOwnerMenu(player, s, stall).open();
        } else {
            shop(player, s, stall);
        }
    }

    /** La tienda del puesto, o el aviso de que aún no tiene. */
    static void shop(Player player, TradersServices s, Stall stall) {
        if (stall.shop() == null || s.stalls().shops().shop(stall.shop()).isEmpty()) {
            s.lang().send(player, "stall.not_selling");
        } else {
            new StallMenu(player, s, stall.shop()).open();
        }
    }

    static Component title(TradersServices s, UUID shop, String key) {
        return s.lang().component(key, "name", s.stalls().shops().shop(shop).map(x -> MenuIcons.plainName(x.name())).orElse(""));
    }

    @Override
    public void build() {
        clear();
        Shops shops = s.stalls().shops();
        Shop now = shops.shop(shop).orElse(null);
        boolean closed = now != null && !now.open();
        lines = now == null || closed ? List.of() : now.lines();
        for (int i = 0; i < LINES && i < lines.size(); i++) {
            setItem(i, icon(shops, lines.get(i)));
        }
        if (lines.isEmpty()) {
            setItem(22, MenuIcons.icon(Material.GLASS_PANE, s.lang().component(closed ? "stall.closed" : "stall.empty"), List.of()));
        }
        setItem(CLOSE, TradersMenus.skin().button(MenuIcons.icon(Material.BARRIER, s.lang().component("shop.back"), List.of())));
    }

    /** Con el nombre del ítem, no con el que le puso quien vende: que nadie venda tierra como diamante. */
    private ItemStack icon(Shops shops, Line line) {
        List<Component> lore = new ArrayList<>();
        lore.add(s.lang().component("shop.price_pay", "price", shops.price(shop, line.price())));
        if (line.stock() > 0) {
            lore.add(s.lang().component("shop.remaining", "count", line.stock()));
        }
        lore.add(s.lang().component(line.stock() == 0 ? "shop.sold_out_never" : "shop.click"));
        return MenuIcons.withLore(line.item(), lore);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == CLOSE) {
            close();
        } else if (slot >= 0 && slot < LINES && slot < lines.size() && lines.get(slot).stock() != 0) {
            new StallBuyMenu(player, s, shop, lines.get(slot)).open();
        }
    }
}
