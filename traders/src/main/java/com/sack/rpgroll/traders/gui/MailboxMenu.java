package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.item.PlayerTradeInventory;
import com.sack.rpgroll.traders.storage.MailRow;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Lo que espera en el buzón y un botón para recogerlo todo. */
public final class MailboxMenu extends InventoryGUI {

    static final int BACK = 45;
    static final int COLLECT = 49;

    private final TradersServices s;

    public MailboxMenu(Player player, TradersServices s) {
        super(player, s.lang().component("mailbox.title"), 54);
        this.s = s;
    }

    @Override
    public void build() {
        clear();
        List<MailRow> rows = s.mailbox().pending(player.getUniqueId());
        if (rows.isEmpty()) {
            setItem(22, MenuIcons.icon(Material.GLASS_PANE, s.lang().component("mailbox.empty"), List.of()));
        }
        for (int i = 0; i < Math.min(45, rows.size()); i++) {
            MailRow r = rows.get(i);
            setItem(i, MenuIcons.icon(Material.CHEST, s.lang().component("mailbox.entry", "reason",
                    r.reason() == null ? "" : r.reason()), r.money() > 0
                    ? List.of(s.lang().component("mailbox.money", "money",
                    s.currency().get().format(r.currency(), r.money())))
                    : List.of()));
        }
        setItem(BACK, MenuIcons.icon(Material.ARROW, s.lang().component("hub.back"), List.of()));
        setItem(COLLECT, MenuIcons.icon(Material.HOPPER, s.lang().component("mailbox.collect"), List.of()));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        if (event.getRawSlot() == COLLECT) {
            int left = s.mailbox().deliver(player.getUniqueId(), new PlayerTradeInventory(player, s.matcher()));
            s.lang().send(player, left == 0 ? "mailbox.collected" : "mailbox.waiting", "count", left);
            build();
        } else if (event.getRawSlot() == BACK) {
            new HubMenu(player, s).open();
        }
    }
}
