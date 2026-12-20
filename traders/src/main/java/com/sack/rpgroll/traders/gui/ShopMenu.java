package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.reputation.Target;
import com.sack.rpgroll.traders.trade.OfferState;
import com.sack.rpgroll.traders.trade.OfferView;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;

/** Las ofertas de un comerciante, de 45 en 45. Clic en una disponible abre la confirmación. */
public final class ShopMenu extends InventoryGUI {

    static final String ID = "shop";
    static final int PAGE = 45;
    static final int PREVIOUS = 45;
    static final int BOARD = 47;
    static final int CLOSE = 49;
    static final int TALK = 51;
    static final int NEXT = 53;

    private final TradersServices s;
    private final TraderVisit visit;
    private final int page;
    private final BoardDef board; // null = este comerciante no tiene tablero
    private List<OfferView> offers = List.of();

    public ShopMenu(Player player, TradersServices s, TraderVisit visit, int page) {
        super(player, TradersMenus.skin().title(ID, MenuIcons.title(s, "shop.title", visit.trader())), 54);
        this.s = s;
        this.visit = visit;
        this.page = Math.max(0, page);
        this.board = visit.trader().board() == null ? null
                : s.contracts().settings().boards().get(visit.trader().board());
    }

    private int pages() {
        return Math.max(1, (offers.size() + PAGE - 1) / PAGE);
    }

    @Override
    public void build() {
        clear();
        offers = s.engine().offers(s.customer(player, visit.trader()), visit);
        int from = Math.min(page, pages() - 1) * PAGE;
        for (int i = 0; i < PAGE && from + i < offers.size(); i++) {
            setItem(i, MenuIcons.offer(s, visit.trader(), offers.get(from + i), true));
        }
        if (from > 0) {
            setItem(PREVIOUS, TradersMenus.arrow(
                    MenuIcons.icon(Material.ARROW, s.lang().component("shop.previous"), List.of()), TradersMenus.PREVIOUS));
        }
        if (from + PAGE < offers.size()) {
            setItem(NEXT, TradersMenus.arrow(
                    MenuIcons.icon(Material.ARROW, s.lang().component("shop.next"), List.of()), TradersMenus.NEXT));
        }
        if (board != null) {
            setItem(BOARD, TradersMenus.arrow(MenuIcons.icon(Material.PAPER,
                    s.lang().component("shop.board", "board", board.name()), List.of()), TradersMenus.BOARD));
        }
        if (!visit.trader().talk().isEmpty()) {
            setItem(TALK, TradersMenus.arrow(MenuIcons.icon(Material.OAK_SIGN, s.lang().component("shop.talk"), List.of()),
                    TradersMenus.TALK));
        }
        List<Component> about = new ArrayList<>();
        about.add(s.lang().component("shop.reputation", "level", s.reputation().level(player.getUniqueId(),
                Target.trader(visit.trader().id())).name()));
        s.schedule().rotatesAt(visit.trader()).ifPresent(at ->
                about.add(s.lang().component("shop.rotates", "time", MenuIcons.until(at))));
        setItem(CLOSE, TradersMenus.skin().button(
                MenuIcons.icon(Material.BARRIER, s.lang().component("shop.back"), about)));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        int slot = event.getRawSlot();
        int from = Math.min(page, pages() - 1) * PAGE;
        if (slot >= 0 && slot < PAGE && from + slot < offers.size()) {
            OfferView offer = offers.get(from + slot);
            if (offer.state() == OfferState.AVAILABLE) {
                new ConfirmMenu(player, s, visit, offer.trade()).open();
            }
        } else if (slot == PREVIOUS && from > 0) {
            new ShopMenu(player, s, visit, page - 1).open();
        } else if (slot == NEXT && from + PAGE < offers.size()) {
            new ShopMenu(player, s, visit, page + 1).open();
        } else if (slot == BOARD && board != null) {
            new BoardMenu(player, s, board, visit).open();
        } else if (slot == TALK && !visit.trader().talk().isEmpty()) {
            new TalkMenu(player, s, visit).open();
        } else if (slot == CLOSE) {
            close();
        }
    }
}
