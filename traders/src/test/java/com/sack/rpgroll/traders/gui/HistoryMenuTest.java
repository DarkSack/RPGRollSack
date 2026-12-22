package com.sack.rpgroll.traders.gui;

import static com.sack.rpgroll.traders.gui.BoardMenuTest.assertShows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.verify;

import com.sack.rpgroll.traders.fakes.FakeItems;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

class HistoryMenuTest {

    final Screen screen = new Screen(BoardMenuTest.YAML);
    private long at = 1000;

    void open() {
        screen.open(() -> new HistoryMenu(screen.player, screen.services, Screen.ANA));
    }

    static byte[] items(Material type, int amount) {
        return FakeItems.codec().encode(List.of(Stacks.plain(type, amount)));
    }

    void row(String trader, String trade, byte[] taken, byte[] results, double money, JournalState state) {
        at += 1000;
        screen.shop.store.saveJournal(new JournalRow(UUID.randomUUID(), Screen.ANA, trader, trade, state, taken, results,
                null, money, at, at));
    }

    @Test
    void aPurchaseShowsWhatCameWithWhomAndWhatWasPaid() {
        row("farmer", "farmer_bread", new byte[0], items(Material.BREAD, 16), 40, JournalState.COMMITTED);
        open();
        assertShows(screen.at(0), "BREAD", "history.with [trader, " + screen.shop.registry.trader("farmer").orElseThrow()
                .displayName() + "]", "history.received", "shop.line [amount, 16, item, ", "history.paid [money, 40.0$]",
                "history.ago [time, ", "history.state [state, COMMITTED]");
        assertFalse(screen.at(0).contains("history.gave"), screen.at(0));
    }

    @Test
    void aSaleShowsWhatWasGivenAndWhatWasCharged() {
        row("farmer", "farmer_wheat", items(Material.WHEAT, 32), new byte[0], -20, JournalState.MAILED);
        open();
        assertShows(screen.at(0), "WHEAT", "history.gave", "shop.line [amount, 32, item, ", "history.earned [money, 20.0$]",
                "history.state [state, MAILED]");
        assertFalse(screen.at(0).contains("history.received"), screen.at(0));
    }

    /** Una compra de 64 picos no puede dar 64 líneas. */
    @Test
    void stacksOfTheSameAreOneLine() {
        row("farmer", "farmer_wheat", FakeItems.codec().encode(List.of(Stacks.plain(Material.WHEAT, 64),
                Stacks.plain(Material.WHEAT, 64), Stacks.plain(Material.BREAD, 1), Stacks.plain(Material.WHEAT, 2))),
                new byte[0], -20, JournalState.COMMITTED);
        open();
        assertShows(screen.at(0), "shop.line [amount, 130, item, ", "shop.line [amount, 1, item, ");
        assertFalse(screen.at(0).contains("[amount, 64,"), screen.at(0));
    }

    @Test
    void boardsTellTheirNameAndTheirContract() {
        row("board:borrado", "borrado_v", new byte[0], new byte[0], 0, JournalState.COMMITTED);
        row("board:campo", "reroll", new byte[0], new byte[0], 50, JournalState.COMMITTED);
        row("board:campo", "saco_v", items(Material.WHEAT, 32), items(Material.EMERALD, 2), -60, JournalState.COMMITTED);
        open();
        assertShows(screen.at(0), "32 de trigo", "history.with [trader, &6Campo]", "history.gave", "history.received");
        assertShows(screen.at(1), "history.reroll", "history.with [trader, &6Campo]", "history.paid [money, 50.0$]");
        assertShows(screen.at(2), "borrado_v", "history.with [trader, borrado]");
    }

    /** Un ítem de un plugin quitado, un comerciante borrado: la fila se ve igual. */
    @Test
    void whatNoLongerExistsDoesNotBreakTheList() {
        row("retirado", "su_trato", new byte[0], "@@no es una pila@@".getBytes(StandardCharsets.UTF_8), 5,
                JournalState.COMMITTED);
        open();
        assertShows(screen.at(0), "PAPER su_trato", "history.with [trader, retirado]", "history.paid");
    }

    @Test
    void theNewestGoesFirstAndOnlyThePageFits() {
        for (int i = 0; i < 50; i++) {
            row("farmer", "t" + i, new byte[0], new byte[0], 0, JournalState.COMMITTED);
        }
        open();
        assertShows(screen.at(0), "PAPER t49");
        assertShows(screen.at(44), "PAPER t5");
        assertShows(screen.at(HistoryMenu.BACK), "hub.back");
        assertEquals(46, screen.shown.size());
    }

    @Test
    void withNothingThereIsANotice() {
        open();
        assertShows(screen.at(22), "history.empty");
    }

    @Test
    void theHubOpensItAndBackReturns() {
        screen.open(() -> new HubMenu(screen.player, screen.services));
        screen.click(HubMenu.HISTORY);
        assertInstanceOf(HistoryMenu.class, screen.current());
        screen.click(HistoryMenu.BACK);
        assertInstanceOf(HubMenu.class, screen.current());
    }

    /** Un admin mirando el de otro no tiene un menú principal al que volver. */
    @Test
    void someoneElsesHistoryJustCloses() {
        screen.open(() -> new HistoryMenu(screen.player, screen.services, new UUID(0, 7)));
        assertShows(screen.at(HistoryMenu.BACK), "shop.back");
        screen.click(HistoryMenu.BACK);
        verify(screen.player).closeInventory();
    }

    @ParameterizedTest
    @EnumSource(value = ClickType.class, names = "LEFT", mode = EnumSource.Mode.EXCLUDE)
    void onlyLeftClickGoesBack(ClickType click) {
        open();
        screen.click(HistoryMenu.BACK, click);
        assertInstanceOf(HistoryMenu.class, screen.current());
    }
}
