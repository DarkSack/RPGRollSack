package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Menú principal del jugador: buzón, reputación, encargos e historial. */
public final class HubMenu extends InventoryGUI {

    static final String ID = "hub";
    static final int MAILBOX = 10;
    static final int REPUTATION = 12;
    static final int CONTRACTS = 14;
    static final int HISTORY = 16;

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
        setItem(CONTRACTS, TradersMenus.skin().button(
                MenuIcons.icon(Material.PAPER, s.lang().component("hub.contracts"), List.of())));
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
        } else if (event.getRawSlot() == CONTRACTS) {
            new ContractsMenu(player, s, null, null).open();
        } else if (event.getRawSlot() == HISTORY) {
            new HistoryMenu(player, s, player.getUniqueId()).open();
        }
    }
}
