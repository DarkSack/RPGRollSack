package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.contract.ContractService.Active;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.registry.ContractSettings;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Los encargos que el jugador tiene aceptados. */
public final class ContractsMenu extends InventoryGUI {

    static final String ID = "contracts";
    static final int FIRST = 10;
    static final int BACK = 22;

    private final TradersServices s;
    private final BoardDef board;
    private final TraderVisit from;
    private List<Active> active = List.of();

    /**
     * @param board el tablero desde el que se abrió, donde se puede entregar lo suyo; null = desde el menú principal
     * @param from  el comerciante de ese tablero; null = ninguno
     */
    public ContractsMenu(Player player, TradersServices s, BoardDef board, TraderVisit from) {
        super(player, TradersMenus.skin().title(ID, s.lang().component("contract.title")), 27);
        this.s = s;
        this.board = board;
        this.from = from;
    }

    @Override
    public void build() {
        clear();
        active = s.contracts().active(player.getUniqueId());
        // Si bajaron max-active puede tener más de los que deja el ajuste, pero nunca más de una fila.
        for (int i = 0; i < Math.min(active.size(), ContractSettings.ROW); i++) {
            setItem(FIRST + i, ContractIcons.active(s, active.get(i), s.lang().component("board.click")));
        }
        if (active.isEmpty()) {
            setItem(13, MenuIcons.icon(Material.GLASS_PANE, s.lang().component("contract.empty"), List.of()));
        }
        setItem(BACK, TradersMenus.skin().button(
                MenuIcons.icon(Material.BARRIER, s.lang().component("hub.back"), List.of())));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        int i = event.getRawSlot() - FIRST;
        if (event.getRawSlot() == BACK) {
            if (board == null) {
                new HubMenu(player, s).open();
            } else {
                new BoardMenu(player, s, board, from).open();
            }
        } else if (i >= 0 && i < Math.min(active.size(), ContractSettings.ROW)) {
            new ContractMenu(player, s, active.get(i).contract().id(), board, from).open();
        }
    }
}
