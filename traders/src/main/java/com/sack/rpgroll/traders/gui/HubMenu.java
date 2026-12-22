package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Menú principal del jugador: buzón, reputación, encargos, historial, catálogo y desbloqueados. */
public final class HubMenu extends InventoryGUI {

    static final String ID = "hub";
    static final int MAILBOX = 10;
    static final int REPUTATION = 12;
    static final int CONTRACTS = 14;
    static final int HISTORY = 16;
    static final int CATALOG = 20;
    static final int UNLOCKED = 24;

    private final TradersServices s;

    public HubMenu(Player player, TradersServices s) {
        super(player, TradersMenus.skin().title(ID, s.lang().component("hub.title")), 27);
        this.s = s;
    }

    @Override
    public void build() {
        button(MAILBOX, Material.CHEST, "hub.mailbox");
        button(REPUTATION, Material.NETHER_STAR, "hub.reputation");
        button(CONTRACTS, Material.PAPER, "hub.contracts");
        button(HISTORY, Material.WRITABLE_BOOK, "hub.history");
        button(CATALOG, Material.BOOK, "hub.catalog");
        button(UNLOCKED, Material.TRIPWIRE_HOOK, "hub.unlocked");
    }

    private void button(int slot, Material material, String key) {
        setItem(slot, TradersMenus.skin().button(MenuIcons.icon(material, s.lang().component(key), List.of())));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        switch (event.getRawSlot()) {
            case MAILBOX -> new MailboxMenu(player, s).open();
            case REPUTATION -> new ReputationMenu(player, s, 0).open();
            case CONTRACTS -> new ContractsMenu(player, s, null, null).open();
            case HISTORY -> new HistoryMenu(player, s, player.getUniqueId()).open();
            case CATALOG -> new CatalogMenu(player, s, 0).open();
            case UNLOCKED -> new UnlockedMenu(player, s, 0).open();
            default -> {
            }
        }
    }
}
