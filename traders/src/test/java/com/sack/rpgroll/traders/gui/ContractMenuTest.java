package com.sack.rpgroll.traders.gui;

import static com.sack.rpgroll.traders.gui.BoardMenuTest.assertShows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.contract.ContractOutcome;
import com.sack.rpgroll.traders.fakes.FakeQuests;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.reputation.Target;
import com.sack.rpgroll.traders.storage.ContractState;
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.UUID;

class ContractMenuTest {

    final Screen screen = new Screen(BoardMenuTest.YAML);

    void open(String contract, String board) {
        screen.open(() -> new ContractMenu(screen.player, screen.services, contract, board == null ? null : screen.board(board),
                null));
    }

    void accept(String contract) {
        assertEquals(ContractOutcome.SUCCESS, screen.contracts.accept(Screen.ANA, screen.board("campo"), contract));
    }

    ContractState state(String contract) {
        return screen.shop.store.contracts.get(Screen.ANA + "|" + contract).state();
    }

    @Test
    void anOfferIsAcceptedAndTheBoardComesBack() {
        open("saco_v", "campo");
        assertShows(screen.at(ContractMenu.INFO), "BUNDLE", "Un saco", "contract.task", "contract.duration");
        assertShows(screen.at(ContractMenu.ACTION), "contract.accept");
        assertEquals("", screen.at(ContractMenu.ABANDON));
        screen.click(ContractMenu.ACTION);
        assertEquals(ContractState.ACTIVE, state("saco_v"));
        verify(screen.lang).send(eq(screen.player), eq("contract.accepted"), eq("contract"), eq("32 de trigo"), eq("time"), any());
        assertInstanceOf(BoardMenu.class, screen.current());
    }

    @Test
    void whatCannotBeAcceptedSaysWhy() {
        open("gran_v", "campo");
        screen.settings = Settings.contracts("max-active: 1\n" + BoardMenuTest.YAML);
        accept("saco_v");
        screen.click(ContractMenu.ACTION);
        verify(screen.lang).send(screen.player, ContractOutcome.TOO_MANY.langKey());
        assertInstanceOf(ContractMenu.class, screen.current());
        open("caza_v", "campo"); // bloqueado
        assertEquals("", screen.at(ContractMenu.ACTION));
        screen.click(ContractMenu.ACTION);
        assertFalse(screen.shop.store.contracts.containsKey(Screen.ANA + "|caza_v"));
    }

    @Test
    void aDeliveryIsHandedOverAtItsBoard() {
        accept("saco_v");
        screen.inventory.with("wheat", 10);
        open("saco_v", "campo");
        assertShows(screen.at(ContractMenu.INFO), "contract.progress [have, 10, amount, 32]", "contract.deadline");
        assertShows(screen.at(ContractMenu.ACTION), "contract.deliver");
        screen.click(ContractMenu.ACTION);
        verify(screen.lang).send(screen.player, ContractOutcome.MISSING_ITEMS.langKey());
        assertInstanceOf(ContractMenu.class, screen.current());
        screen.inventory.with("wheat", 22);
        screen.click(ContractMenu.ACTION);
        assertEquals(ContractState.DONE, state("saco_v"));
        assertEquals(1, screen.notices.size()); // el aviso lo manda el plugin: aquí no se repite
        verify(screen.lang, never()).send(screen.player, ContractOutcome.SUCCESS.langKey());
        assertInstanceOf(BoardMenu.class, screen.current());
    }

    @Test
    void awayFromItsBoardItSaysWhereToDeliver() {
        accept("saco_v");
        for (String elsewhere : new String[]{null, "mina"}) {
            open("saco_v", elsewhere);
            assertEquals("", screen.at(ContractMenu.ACTION));
            assertShows(screen.at(ContractMenu.INFO), "contract.deliver_at [board, &6Campo]");
        }
    }

    /** Al día siguiente, o tras volver a sortear, el tablero ya no lo ofrece. */
    @Test
    void aDeliveryThatLeftTheBoardIsStillHandedOverThere() {
        accept("saco_v");
        screen.inventory.with("wheat", 32);
        screen.settings = Settings.contracts(BoardMenuTest.YAML.replace("templates: [saco, caza, gran, raro]",
                "templates: [caza, gran, raro]"));
        screen.open(() -> new BoardMenu(screen.player, screen.services, screen.board("campo"), null));
        assertFalse(screen.shown.toString().contains("Un saco"), screen.shown.toString());
        assertShows(screen.at(BoardMenu.CONTRACTS), "board.deliver_here [count, 1]");
        screen.click(BoardMenu.CONTRACTS);
        screen.click(10);
        screen.click(ContractMenu.ACTION);
        assertEquals(ContractState.DONE, state("saco_v"));
        assertInstanceOf(BoardMenu.class, screen.current());
        assertFalse(screen.at(BoardMenu.CONTRACTS).contains("board.deliver_here"));
        screen.click(BoardMenu.CONTRACTS);
        screen.click(ContractsMenu.BACK);
        assertInstanceOf(BoardMenu.class, screen.current());
    }

    @Test
    void aMissionIsNotDelivered() {
        accept("gran_v");
        screen.quests.progress.put(FakeQuests.key(Screen.ANA, "traders_gran_v"), 12);
        open("gran_v", "campo");
        assertEquals("", screen.at(ContractMenu.ACTION));
        assertShows(screen.at(ContractMenu.INFO), "contract.progress [have, 12, amount, 99]");
        assertFalse(screen.at(ContractMenu.INFO).contains("contract.deliver_at"));
    }

    @Test
    void abandoningTellsThePriceAndAsksTwice() {
        accept("saco_v");
        open("saco_v", null);
        assertShows(screen.at(ContractMenu.ABANDON), "contract.abandon", "contract.points [points, &c-4, target, ");
        screen.click(ContractMenu.ABANDON);
        assertEquals(ContractState.ACTIVE, state("saco_v"));
        assertShows(screen.at(ContractMenu.ABANDON), "contract.abandon_confirm", "contract.points [points, &c-4, target, ");
        screen.click(ContractMenu.ABANDON);
        assertEquals(ContractState.ABANDONED, state("saco_v"));
        assertEquals(-4, screen.shop.reputation.points(Screen.ANA, Target.trader("farmer")), 1e-9);
        assertInstanceOf(ContractsMenu.class, screen.current());
    }

    @Test
    void oneThatIsGoneWithTheMenuOpenDoesNothing() {
        accept("saco_v");
        open("saco_v", null);
        screen.settings = Settings.contracts("boards: {}");
        screen.click(ContractMenu.ABANDON);
        assertShows(screen.at(ContractMenu.INFO), "contract.outcome.not_offered");
        assertEquals("", screen.at(ContractMenu.ABANDON));
        assertEquals("", screen.at(ContractMenu.ACTION));
    }

    @Test
    void backGoesWhereItCameFrom() {
        open("saco_v", null);
        screen.click(ContractMenu.BACK);
        assertInstanceOf(ContractsMenu.class, screen.current());
        TraderVisit visit = new TraderVisit(Screen.farmer("campo"), null);
        screen.open(() -> new ContractMenu(screen.player, screen.services, "saco_v", screen.board("campo"), visit));
        screen.click(ContractMenu.BACK);
        assertInstanceOf(BoardMenu.class, screen.current());
        screen.click(BoardMenu.BACK);
        assertInstanceOf(ShopMenu.class, screen.current());
    }

    // ---- los aceptados

    @Test
    void theAcceptedOnesWithTheirProgress() {
        accept("saco_v");
        screen.shop.clock.advance(Duration.ofMinutes(1));
        accept("gran_v");
        screen.inventory.with("wheat", 40);
        screen.open(() -> new ContractsMenu(screen.player, screen.services, null, null));
        assertShows(screen.at(10), "BUNDLE", "Un saco", "contract.progress [have, 32, amount, 32]", "contract.deadline",
                "contract.deliver_at [board, &6Campo]", "board.click");
        assertShows(screen.at(11), "Gran caza", "contract.progress [have, 0, amount, 99]");
        screen.click(11);
        assertInstanceOf(ContractMenu.class, screen.current());
        assertShows(screen.at(ContractMenu.INFO), "Gran caza");
    }

    @Test
    void withNoneItSaysSoAndGoesBackToTheHub() {
        screen.open(() -> new ContractsMenu(screen.player, screen.services, null, null));
        assertShows(screen.at(13), "contract.empty");
        screen.click(13);
        assertInstanceOf(ContractsMenu.class, screen.current());
        screen.click(ContractsMenu.BACK);
        assertInstanceOf(HubMenu.class, screen.current());
        screen.click(HubMenu.CONTRACTS);
        assertInstanceOf(ContractsMenu.class, screen.current());
    }

    @ParameterizedTest
    @EnumSource(value = ClickType.class, names = "LEFT", mode = EnumSource.Mode.EXCLUDE)
    void onlyLeftClickDoesSomething(ClickType click) {
        open("gran_v", "campo");
        screen.click(ContractMenu.ACTION, click);
        assertTrue(screen.shop.store.contracts.isEmpty());
        accept("gran_v");
        open("gran_v", "campo");
        screen.click(ContractMenu.ABANDON, click);
        screen.click(ContractMenu.ABANDON, click);
        screen.click(ContractMenu.BACK, click);
        assertEquals(ContractState.ACTIVE, state("gran_v"));
        assertInstanceOf(ContractMenu.class, screen.current());
        screen.open(() -> new ContractsMenu(screen.player, screen.services, null, null));
        screen.click(10, click);
        screen.click(ContractsMenu.BACK, click);
        assertInstanceOf(ContractsMenu.class, screen.current());
    }

    // ---- el historial

    @Test
    void theHistoryNamesTheBoardAndTheContract() {
        when(screen.lang.raw("history.reroll")).thenReturn("sorteo");
        Player player = mock(Player.class);
        UUID id = new UUID(0, 9);
        when(player.getUniqueId()).thenReturn(id);
        row(id, "board:campo", "saco_v", 5000);
        row(id, "board:campo", "reroll", 4000);
        row(id, "board:borrado", "borrado_v", 3000);
        row(id, "farmer", "farmer_wheat", 2000);
        HubMenu.history(player, screen.services);
        line(player, "&6Campo", "32 de trigo");
        line(player, "&6Campo", "sorteo");
        line(player, "borrado", "borrado_v");
        line(player, screen.shop.registry.trader("farmer").orElseThrow().displayName(), "farmer_wheat");
    }

    private void row(UUID player, String trader, String trade, long at) {
        screen.shop.store.saveJournal(new JournalRow(UUID.randomUUID(), player, trader, trade, JournalState.COMMITTED,
                new byte[0], new byte[0], null, 0, at, at));
    }

    private void line(Player player, String trader, String trade) {
        verify(screen.lang).send(eq(player), eq("history.line"), eq("time"), any(), eq("trader"), eq(trader), eq("trade"),
                eq(trade), eq("state"), eq(JournalState.COMMITTED));
    }
}
