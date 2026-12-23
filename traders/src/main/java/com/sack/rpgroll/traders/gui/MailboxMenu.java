package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.storage.MailRow;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Lo que espera en el buzón y un botón para recogerlo todo. */
public final class MailboxMenu extends InventoryGUI {

    static final String ID = "mailbox";
    static final int BACK = 45;
    static final int COLLECT = 49;
    private static final int LINES = 8;

    private final TradersServices s;

    public MailboxMenu(Player player, TradersServices s) {
        super(player, TradersMenus.skin().title(ID, s.lang().component("mailbox.title")), 54);
        this.s = s;
    }

    @Override
    public void build() {
        clear();
        setItem(BACK, TradersMenus.skin().button(
                MenuIcons.icon(Material.ARROW, s.lang().component("hub.back"), List.of())));
        setItem(COLLECT, TradersMenus.skin().button(
                MenuIcons.icon(Material.HOPPER, s.lang().component("mailbox.collect"), List.of())));
        s.whenLoaded(s.mailbox().pending(player.getUniqueId()), player, this::show);
    }

    private void show(List<MailRow> rows) {
        for (int i = 0; i < 45; i++) {
            setItem(i, i < rows.size() ? entry(rows.get(i)) : null);
        }
        if (rows.isEmpty()) {
            setItem(22, MenuIcons.icon(Material.GLASS_PANE, s.lang().component("mailbox.empty"), List.of()));
        }
    }

    private ItemStack entry(MailRow r) {
        List<ItemStack> items = s.stacks(r.items());
        Component name = s.lang().component("mailbox.entry", "reason", r.reason() == null ? "" : r.reason());
        List<Component> lore = new ArrayList<>();
        items.stream().limit(LINES).forEach(i -> lore.add(MenuIcons.line(s, i, i.getAmount())));
        if (items.size() > LINES) {
            lore.add(s.lang().component("mailbox.more", "count", items.size() - LINES));
        }
        if (r.money() > 0) {
            lore.add(s.lang().component("mailbox.money", "money", s.currency().get().format(r.currency(), r.money())));
        }
        if (items.isEmpty()) {
            return MenuIcons.icon(Material.CHEST, name, lore);
        }
        lore.add(0, name);
        return MenuIcons.withLore(items.get(0), lore);
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        if (event.getRawSlot() == COLLECT) {
            s.collectMail(player, this::build);
        } else if (event.getRawSlot() == BACK) {
            new HubMenu(player, s).open();
        }
    }
}
