package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.contract.ContractOutcome;
import com.sack.rpgroll.traders.contract.ContractService.BoardOffer;
import com.sack.rpgroll.traders.contract.Slot;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.registry.ContractSettings;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Los encargos de un tablero: arriba los diarios, debajo los semanales y, algunos días, el especial. */
public final class BoardMenu extends InventoryGUI {

    static final String ID = "board";
    static final int DAILY = 10;
    static final int WEEKLY = 19;
    static final int SPECIAL = 31;
    static final int CONTRACTS = 47;
    static final int BACK = 49;
    static final int REROLL = 51;

    private final TradersServices s;
    private final BoardDef board;
    private final TraderVisit from;
    private final Map<Integer, BoardOffer> offers = new HashMap<>();
    private boolean sure; // ya pulsó una vez volver a sortear

    /** @param from el comerciante que lo abrió; null = un comando */
    public BoardMenu(Player player, TradersServices s, BoardDef board, TraderVisit from) {
        super(player, TradersMenus.skin().title(ID, s.lang().component("board.title", "name",
                MenuIcons.plainName(board.name()))), 54);
        this.s = s;
        this.board = board;
        this.from = from;
    }

    @Override
    public void build() {
        clear();
        offers.clear();
        Map<Slot, Integer> next = new HashMap<>(Map.of(Slot.DAILY, DAILY, Slot.WEEKLY, WEEKLY, Slot.SPECIAL, SPECIAL));
        for (BoardOffer offer : s.contracts().board(player.getUniqueId(), board)) {
            int slot = next.merge(offer.offer().contract().slot(), 1, Integer::sum) - 1;
            offers.put(slot, offer);
            setItem(slot, ContractIcons.offer(s, offer));
        }
        if (offers.isEmpty()) {
            setItem(22, MenuIcons.icon(Material.GLASS_PANE, s.lang().component("board.empty"), List.of()));
        }
        setItem(CONTRACTS, TradersMenus.skin().button(
                MenuIcons.icon(Material.WRITABLE_BOOK, s.lang().component("hub.contracts"), toDeliver())));
        setItem(BACK, TradersMenus.skin().button(MenuIcons.icon(Material.BARRIER,
                s.lang().component(from == null ? "shop.back" : "hub.back"), List.of())));
        setItem(REROLL, TradersMenus.skin().button(
                MenuIcons.icon(Material.ENDER_EYE, s.lang().component("board.reroll"), reroll())));
    }

    /** Uno aceptado ayer, o antes de volver a sortear, ya no está entre las ofertas, pero se entrega aquí. */
    private List<Component> toDeliver() {
        long count = s.contracts().active(player.getUniqueId()).stream()
                .filter(a -> a.contract().delivery() && a.row().board().equals(board.id())).count();
        return count == 0 ? List.of() : List.of(s.lang().component("board.deliver_here", "count", count));
    }

    private List<Component> reroll() {
        int left = s.contracts().rerollsLeft(player.getUniqueId(), board);
        if (left == 0) {
            return List.of(s.lang().component("contract.outcome.no_rerolls"));
        }
        Component count = s.lang().component("board.reroll_left", "count", left);
        ContractSettings settings = s.contracts().settings();
        if (settings.rerollPrice() == 0) {
            return List.of(count);
        }
        return List.of(count, s.lang().component(sure ? "board.reroll_confirm" : "board.reroll_price", "price",
                s.currency().get().format(settings.rerollCurrency(), settings.rerollPrice())));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        BoardOffer offer = offers.get(event.getRawSlot());
        if (offer != null) {
            if (ContractIcons.open(offer)) {
                new ContractMenu(player, s, offer.offer().contract().id(), board, from).open();
            }
            return;
        }
        switch (event.getRawSlot()) {
            case CONTRACTS -> new ContractsMenu(player, s, board, from).open();
            case REROLL -> rerollClicked();
            case BACK -> back();
            default -> {
            }
        }
    }

    private void rerollClicked() {
        if (s.contracts().rerollsLeft(player.getUniqueId(), board) == 0) {
            return;
        }
        if (!sure && s.contracts().settings().rerollPrice() > 0) {
            sure = true;
        } else {
            sure = false;
            ContractOutcome outcome = s.contracts().reroll(player.getUniqueId(), board);
            s.lang().send(player, outcome == ContractOutcome.SUCCESS ? "board.rerolled" : outcome.langKey());
        }
        build();
    }

    private void back() {
        if (from == null || s.reputation().closed(player.getUniqueId(), from.trader())) {
            close();
        } else {
            new ShopMenu(player, s, from, 0).open();
        }
    }
}
