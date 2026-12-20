package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.storage.JournalRow;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.time.Instant;
import java.util.List;

/** Menú principal del jugador: buzón, reputación e historial. */
public final class HubMenu extends InventoryGUI {

    static final String ID = "hub";
    static final int MAILBOX = 11;
    static final int REPUTATION = 13;
    static final int HISTORY = 15;

    private final TradersServices s;

    public HubMenu(Player player, TradersServices s) {
        super(player, TradersMenus.skin().title(ID, s.lang().component("hub.title")), 27);
        this.s = s;
    }

    @Override
    public void build() {
        setItem(MAILBOX, TradersMenus.skin().button(
                MenuIcons.icon(Material.CHEST, s.lang().component("hub.mailbox"), List.of())));
        setItem(REPUTATION, TradersMenus.skin().button(
                MenuIcons.icon(Material.NETHER_STAR, s.lang().component("hub.reputation"), List.of())));
        setItem(HISTORY, TradersMenus.skin().button(
                MenuIcons.icon(Material.WRITABLE_BOOK, s.lang().component("hub.history"), List.of())));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        if (event.getRawSlot() == MAILBOX) {
            new MailboxMenu(player, s).open();
        } else if (event.getRawSlot() == REPUTATION) {
            new ReputationMenu(player, s, 0).open();
        } else if (event.getRawSlot() == HISTORY) {
            close();
            history(player, s);
        }
    }

    /** Las últimas 10 transacciones del jugador, en el chat. */
    public static void history(Player player, TradersServices s) {
        s.whenLoaded(s.store().history(player.getUniqueId(), 10), player, rows -> showHistory(player, s, rows));
    }

    private static void showHistory(Player player, TradersServices s, List<JournalRow> rows) {
        if (rows.isEmpty()) {
            s.lang().send(player, "history.empty");
            return;
        }
        s.lang().send(player, "history.header");
        for (JournalRow r : rows) {
            s.lang().send(player, "history.line", "time", MenuIcons.time(Instant.ofEpochMilli(r.createdAt())),
                    "trader", s.registry().trader(r.trader()).map(t -> t.displayName()).orElse(r.trader()),
                    "trade", r.trade(), "state", r.state());
        }
    }
}
