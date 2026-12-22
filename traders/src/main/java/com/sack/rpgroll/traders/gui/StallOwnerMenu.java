package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.util.ComponentUtils;
import com.sack.rpgroll.traders.stall.Shops.Shop;
import com.sack.rpgroll.traders.stall.Stall;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** El puesto visto por su dueño: qué tienda enseña, verlo como un cliente y recogerlo. */
public final class StallOwnerMenu extends InventoryGUI {

    static final String ID = "stall_owner";
    static final int SHOPS = 36;
    static final int AS_CUSTOMER = 47;
    static final int CLOSE = 49;
    static final int PICK_UP = 51;

    private final TradersServices s;
    private Stall stall;
    private List<Shop> shops = List.of();

    StallOwnerMenu(Player player, TradersServices s, Stall stall) {
        super(player, TradersMenus.skin().title(ID, s.lang().component("stall.owner_title")), 54);
        this.s = s;
        this.stall = stall;
    }

    @Override
    public void build() {
        clear();
        shops = s.stalls().shops().of(player.getUniqueId());
        for (int i = 0; i < SHOPS && i < shops.size(); i++) {
            setItem(i, icon(shops.get(i)));
        }
        if (shops.isEmpty()) {
            setItem(22, MenuIcons.icon(Material.GLASS_PANE, s.lang().component("stall.no_shops"),
                    List.of(s.lang().component("stall.no_shops_how"))));
        }
        button(AS_CUSTOMER, Material.SPYGLASS, "stall.as_customer");
        button(CLOSE, Material.BARRIER, "shop.back");
        button(PICK_UP, Material.BARREL, "stall.pick_up");
    }

    private void button(int slot, Material material, String key) {
        setItem(slot, TradersMenus.skin().button(MenuIcons.icon(material, s.lang().component(key), List.of())));
    }

    private ItemStack icon(Shop shop) {
        boolean chosen = shop.id().equals(stall.shop());
        List<Component> lore = new ArrayList<>();
        lore.add(s.lang().component("stall.shop_lines", "count", shop.lines().size()));
        if (!shop.open()) {
            lore.add(s.lang().component("stall.shop_closed"));
        }
        lore.add(s.lang().component(chosen ? "stall.shop_chosen" : "stall.shop_click"));
        // Un cofre no serviría: el cliente no le dibuja el brillo.
        ItemStack icon = MenuIcons.icon(Material.BARREL, ComponentUtils.parse(shop.name()), lore);
        return chosen ? MenuIcons.glow(icon) : icon;
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        int slot = event.getRawSlot();
        Stall now = s.stalls().now(stall).orElse(null);
        if (slot == CLOSE || now == null) {
            close();
            return;
        }
        stall = now;
        if (slot == AS_CUSTOMER) {
            StallMenu.shop(player, s, stall);
        } else if (slot == PICK_UP && stall.chest() != null) {
            s.lang().send(player, "stall.chest_first");
        } else if (slot == PICK_UP) {
            pickUp();
        } else if (slot >= 0 && slot < SHOPS && slot < shops.size()) {
            choose(shops.get(slot));
        }
    }

    private void choose(Shop shop) {
        if (s.stalls().choose(stall, shop.id())) {
            s.lang().send(player, "stall.chosen", "shop", shop.name());
        } else {
            s.lang().send(player, "stall.not_chosen");
        }
        s.stalls().now(stall).ifPresent(now -> stall = now);
        build();
    }

    private void pickUp() {
        s.stalls().pickUp(stall).flatMap(s.own()::create).ifPresent(item -> {
            player.getInventory().addItem(item).values()
                    .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            s.lang().send(player, "stall.picked_up");
            close();
        });
    }
}
