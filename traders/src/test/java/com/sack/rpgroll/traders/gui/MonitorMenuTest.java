package com.sack.rpgroll.traders.gui;

import static com.sack.rpgroll.traders.gui.BoardMenuTest.assertShows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.contract.ContractService;
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

class MonitorMenuTest {

    final Screen screen = new Screen(BoardMenuTest.YAML);

    void deal(String trader, String trade, String currency, double money, Duration ago) {
        long at = System.currentTimeMillis() - ago.toMillis();
        screen.shop.store.saveJournal(new JournalRow(UUID.randomUUID(), UUID.randomUUID(), trader, trade,
                JournalState.COMMITTED, new byte[0], new byte[0], currency, money, at, at));
    }

    void open() {
        screen.open(() -> new AdminMenu(screen.player, screen.services, 0));
        screen.click(AdminMenu.MONITOR);
    }

    @Test
    void theLastWeekWithTheBiggestFirst() {
        deal("farmer", "farmer_wheat", null, -3, Duration.ofHours(1));
        deal("farmer", "farmer_wheat", null, -4, Duration.ofDays(6));
        deal("blacksmith", "blacksmith_pickaxe", null, 120, Duration.ofHours(1));
        deal("blacksmith", "blacksmith_pickaxe", null, 500, Duration.ofDays(8));
        deal("cave_goblin", "cave_goblin_iron", null, 0, Duration.ofHours(1));
        screen.shop.demand.record("blacksmith", "blacksmith_pickaxe", 5);
        double pressure = screen.shop.demand.pressure("blacksmith", "blacksmith_pickaxe");
        assertTrue(pressure > 0);
        open();
        assertInstanceOf(MonitorMenu.class, screen.current());
        assertEquals(3, screen.shown.keySet().stream().filter(i -> i < PagedMenu.PAGE).count());
        assertShows(screen.at(0), "monitor.base [money, 120.0$]");
        assertShows(screen.at(0), "monitor.price [money, " + Math.round(12000 * (1 + pressure)) / 100.0 + "$]");
        assertShows(screen.at(0), "monitor.pressure [percent, " + TradersServices.number(100 * pressure) + "]");
        assertShows(screen.at(0), "monitor.deals [count, 1]");
        assertShows(screen.at(0), "monitor.charged [money, 120.0$]");
        assertShows(screen.at(1), "monitor.deals [count, 2]");
        assertShows(screen.at(1), "monitor.paid [money, 7.0$]");
        assertShows(screen.at(2), "monitor.deals [count, 1]");
        screen.click(0); // solo informa
        assertInstanceOf(MonitorMenu.class, screen.current());
        screen.click(PagedMenu.BACK);
        assertInstanceOf(AdminMenu.class, screen.current());
    }

    @Test
    void theSummaryGoesByCurrency() {
        deal("blacksmith", "blacksmith_pickaxe", null, 120, Duration.ZERO);
        deal("farmer", "farmer_wheat", null, -20, Duration.ZERO);
        deal("farmer", "farmer_wheat", "gemas", -2, Duration.ZERO);
        open();
        assertShows(screen.at(MonitorMenu.SUMMARY),
                "monitor.summary_line [charged, 120.0$, paid, 20.0$, difference, 100.0$]");
        assertShows(screen.at(MonitorMenu.SUMMARY),
                "monitor.summary_line [charged, 0.0$, paid, 2.0$, difference, -2.0$]");
    }

    /** Lo borrado y lo apagado también movió dinero. */
    @Test
    void deletedTradesAndContractsAreThere() {
        deal("el_de_antes", "ya_no_existe", null, 10, Duration.ZERO);
        deal(ContractService.JOURNAL_PREFIX + "campo", ContractService.REROLL, null, 5, Duration.ZERO);
        deal(ContractService.JOURNAL_PREFIX + "campo", "saco_v", null, -1, Duration.ZERO);
        open();
        assertShows(screen.at(0), "ya_no_existe");
        assertShows(screen.at(0), "el_de_antes");
        assertShows(screen.at(1), "history.reroll");
        assertShows(screen.at(1), "Campo");
        assertShows(screen.at(2), "BUNDLE");
    }

    @Test
    void nothingToShow() {
        open();
        assertShows(screen.at(22), "monitor.empty");
    }
}
