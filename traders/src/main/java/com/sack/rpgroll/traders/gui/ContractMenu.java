package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.contract.ContractDef;
import com.sack.rpgroll.traders.contract.ContractOutcome;
import com.sack.rpgroll.traders.contract.ContractService.Active;
import com.sack.rpgroll.traders.contract.ContractService.BoardOffer;
import com.sack.rpgroll.traders.contract.ContractService.Status;
import com.sack.rpgroll.traders.item.PlayerTradeInventory;
import com.sack.rpgroll.traders.item.TradeInventory;
import com.sack.rpgroll.traders.model.TraderVisit;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Un encargo: aceptarlo, entregarlo en su tablero o abandonarlo. */
public final class ContractMenu extends InventoryGUI {

    static final String ID = "contract";
    static final int INFO = 4;
    static final int ACTION = 11;
    static final int ABANDON = 13;
    static final int BACK = 15;

    private final TradersServices s;
    private final String contract;
    private final BoardDef board;
    private final TraderVisit from;
    private Active active;     // null = no lo tiene aceptado
    private BoardOffer offer;  // null = no está en este tablero
    private boolean sure;      // ya pulsó una vez abandonar

    /**
     * @param board el tablero desde el que se abrió; null = desde sus encargos
     * @param from  el comerciante de ese tablero, para poder volver a su tienda; null = ninguno
     */
    public ContractMenu(Player player, TradersServices s, String contract, BoardDef board, TraderVisit from) {
        super(player, TradersMenus.skin().title(ID, s.lang().component("board.title", "name",
                MenuIcons.plainName(s.contracts().settings().contract(contract).map(ContractDef::title)
                        .orElse(contract)))), 27);
        this.s = s;
        this.contract = contract;
        this.board = board;
        this.from = from;
    }

    private void look() {
        active = s.contracts().active(player.getUniqueId()).stream()
                .filter(a -> a.contract().id().equals(contract)).findFirst().orElse(null);
        offer = board == null ? null : s.contracts().board(player.getUniqueId(), board).stream()
                .filter(o -> o.offer().contract().id().equals(contract)).findFirst().orElse(null);
    }

    private boolean canDeliver() {
        return active != null && active.contract().delivery() && board != null && active.row().board().equals(board.id());
    }

    private boolean canAccept() {
        return active == null && offer != null && offer.status() == Status.AVAILABLE;
    }

    @Override
    public void build() {
        clear();
        look();
        if (active != null) {
            setItem(INFO, ContractIcons.active(s, active, null));
        } else if (offer != null) {
            setItem(INFO, ContractIcons.offer(s, offer));
        } else {
            setItem(INFO, MenuIcons.icon(Material.GRAY_DYE, s.lang().component("contract.outcome.not_offered"), List.of()));
        }
        if (canDeliver()) {
            setItem(ACTION, TradersMenus.arrow(MenuIcons.icon(Material.CHEST, s.lang().component("contract.deliver"),
                    List.of()), TradersMenus.DELIVER));
        } else if (canAccept()) {
            setItem(ACTION, TradersMenus.arrow(MenuIcons.icon(Material.LIME_CONCRETE, s.lang().component("contract.accept"),
                    List.of()), TradersMenus.ACCEPT));
        }
        if (active != null) {
            List<Component> cost = ContractIcons.points(s, s.contracts().penalty(active.contract()));
            setItem(ABANDON, TradersMenus.arrow(MenuIcons.icon(Material.RED_CONCRETE,
                    s.lang().component(sure ? "contract.abandon_confirm" : "contract.abandon"), cost), TradersMenus.ABANDON));
        }
        setItem(BACK, TradersMenus.skin().button(
                MenuIcons.icon(Material.BARRIER, s.lang().component("hub.back"), List.of())));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        switch (event.getRawSlot()) {
            case ACTION -> {
                if (canDeliver()) {
                    // El aviso de que se cumplió lo manda el plugin, como el de las misiones.
                    done(s.contracts().deliver(player.getUniqueId(), board.id(), contract));
                } else if (canAccept()) {
                    accept();
                }
            }
            case ABANDON -> {
                if (active == null) {
                    return;
                }
                if (sure) {
                    done(s.contracts().abandon(player.getUniqueId(), contract));
                } else {
                    sure = true;
                    build();
                }
            }
            case BACK -> back();
            default -> {
            }
        }
    }

    private void accept() {
        ContractDef def = offer.offer().contract();
        ContractOutcome outcome = s.contracts().accept(player.getUniqueId(), board, contract);
        if (outcome == ContractOutcome.SUCCESS) {
            s.lang().send(player, "contract.accepted", "contract", def.name(), "time",
                    ContractIcons.duration(def.duration()));
            if (s.contracts().settings().givePaper()) {
                List<ItemStack> paper = List.of(s.own().paper(def));
                TradeInventory inventory = new PlayerTradeInventory(player, s.matcher());
                if (inventory.canFit(paper, List.of())) {
                    inventory.give(paper);
                }
            }
        }
        done(outcome);
    }

    private void done(ContractOutcome outcome) {
        if (outcome == ContractOutcome.SUCCESS) {
            back();
        } else {
            s.lang().send(player, outcome.langKey());
            build();
        }
    }

    private void back() {
        if (board == null) {
            new ContractsMenu(player, s, null, null).open();
        } else {
            new BoardMenu(player, s, board, from).open();
        }
    }
}
