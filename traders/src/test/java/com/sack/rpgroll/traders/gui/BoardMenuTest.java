package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.sack.rpgroll.traders.contract.ContractOutcome;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.reputation.Target;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;

class BoardMenuTest {

    /** Todo cabe siempre, así que salen todos, en cualquier orden. */
    static final String YAML = """
            reroll: { price: 50, per-day: 2 }
            boards:
              campo: { name: '&6Campo', daily: 7, weekly: 7, special-chance: 1, templates: [saco, caza, gran, raro] }
              mina: { name: Mina, daily: 7, weekly: 0, templates: [saco] }
            templates:
              saco: { type: DELIVERY, title: '&aUn saco', icon: BUNDLE, duration: 24h, cooldown: 3d, variants: { v: {
                name: 32 de trigo, item: wheat, amount: 32,
                reward: { money: 60, items: [{ item: emerald, amount: 2 }], reputation: { farmer: 8, cave_goblin: -2 } } } } }
              caza: { type: HUNT, title: Caza, icon: IRON_SWORD, duration: 90m,
                requires: { reputation: { cave_goblin: known }, permission: a.b },
                variants: { v: { name: 10 zombis, entity: ZOMBIE, amount: 10, reward: { money: 40 } } } }
              gran: { type: HUNT, title: Gran caza, icon: BOW, slot: weekly, duration: 7d, variants: { v: { name: 99 zombis,
                entity: ZOMBIE, amount: 99, reward: { money: 400 } } } }
              raro: { type: HUNT, title: Raro, icon: AMETHYST_SHARD, slot: special, duration: 24h, variants: { v: { name: 1 bruja,
                entity: WITCH, amount: 1, reward: { money: 9 } } } }
            """;

    final Screen screen = new Screen(YAML);

    void open() {
        open("campo", null);
    }

    void open(String board, TraderVisit from) {
        screen.open(() -> new BoardMenu(screen.player, screen.services, screen.board(board), from));
    }

    int slotOf(String text) {
        return IntStream.range(0, 45).filter(i -> screen.at(i).contains(text)).findFirst().orElseThrow();
    }

    String offer(String text) {
        return screen.at(slotOf(text));
    }

    static void assertShows(String item, String... parts) {
        for (String part : parts) {
            assertTrue(item.contains(part), part + " en " + item);
        }
    }

    @Test
    void anOfferTellsWhatHowMuchAndUntilWhen() {
        open();
        String saco = offer("Un saco");
        assertTrue(saco.startsWith("BUNDLE"), saco);
        assertShows(saco, "contract.task [type, DELIVERY, name, 32 de trigo]", "contract.reward", "shop.price_get [price, 60.0$]",
                "shop.line [amount, 2, item, minecraft:emerald]", "contract.points [points, &a+8, target, ",
                "contract.points [points, &c-2, target, ", "contract.duration [time, 24 h]", "board.until", "board.click");
        assertShows(offer("Gran caza"), "contract.duration [time, 7 d]");
        assertShows(offer("10 zombis"), "contract.duration [time, 1 h 30 min]");
    }

    @Test
    void dailyWeeklyAndSpecialGoInTheirRows() {
        open();
        assertEquals(21, slotOf("Un saco") + slotOf("10 zombis")); // 10 y 11, en cualquier orden
        assertEquals(19, slotOf("Gran caza"));
        assertEquals(31, slotOf("Raro"));
    }

    @Test
    void whatIsLockedGoesGreyAndTellsWhatIsMissing() {
        open();
        String caza = offer("10 zombis");
        assertTrue(caza.startsWith("GRAY_DYE"), caza);
        assertShows(caza, "Caza", "shop.needs_reputation [level, ", "shop.needs_permission");
        assertFalse(caza.contains("board.click"), caza);
        screen.click(slotOf("10 zombis"));
        assertInstanceOf(BoardMenu.class, screen.current());
    }

    @Test
    void everyStateIsTold() {
        screen.inventory.with("wheat", 32);
        open();
        screen.contracts.accept(Screen.ANA, screen.board("campo"), "saco_v");
        open();
        assertShows(offer("Un saco"), "BUNDLE", "board.active", "(brilla)");
        assertFalse(offer("Gran caza").contains("(brilla)"));
        screen.contracts.deliver(Screen.ANA, "campo", "saco_v");
        open();
        assertShows(offer("Un saco"), "GRAY_DYE", "board.done");
        screen.shop.clock.advance(Duration.ofDays(1));
        open();
        assertShows(offer("Un saco"), "GRAY_DYE", "board.cooldown [time, ");
    }

    @Test
    void anUnpayableOneAndAnotherOfTheSameKindAreTold() {
        screen.settings = Settings.contracts("""
                boards: { campo: { daily: 7, weekly: 0, templates: [saco, gema] } }
                templates:
                  saco: { type: DELIVERY, duration: 30d, variants: {
                    a: { name: Uno, item: wheat, amount: 1, reward: { money: 1 } },
                    b: { name: Dos, item: wheat, amount: 2, reward: { money: 1 } } } }
                  gema: { type: DELIVERY, duration: 24h, variants: { v: { name: Gema, item: wheat, amount: 1,
                    reward: { items: [{ item: 'item:gema', amount: 1 }] } } } }
                """);
        open();
        assertShows(offer("Gema"), "GRAY_DYE", "shop.broken");
        String first = screen.shown.toString().contains("Uno") ? "saco_a" : "saco_b";
        screen.contracts.accept(Screen.ANA, screen.board("campo"), first);
        String other = first.equals("saco_a") ? "Dos" : "Uno";
        for (int day = 0; day < 20 && !screen.shown.toString().contains(other); day++) {
            screen.shop.clock.advance(Duration.ofDays(1));
            open();
        }
        assertShows(offer(other), "GRAY_DYE", "board.busy");
    }

    @Test
    void clickingAnOfferOpensIt() {
        open();
        screen.click(slotOf("Un saco"));
        assertInstanceOf(ContractMenu.class, screen.current());
        assertShows(screen.at(ContractMenu.INFO), "Un saco");
    }

    @Test
    void rerollingIsChargedOnTheSecondClick() {
        screen.money.balance.put(Screen.ANA, 60.0);
        open();
        assertShows(screen.at(BoardMenu.REROLL), "board.reroll", "board.reroll_price [price, 50.0$]", "board.reroll_left [count, 2]");
        screen.click(BoardMenu.REROLL);
        assertEquals(60, screen.money.of(Screen.ANA));
        assertShows(screen.at(BoardMenu.REROLL), "board.reroll_confirm [price, 50.0$]");
        screen.click(BoardMenu.REROLL);
        assertEquals(10, screen.money.of(Screen.ANA));
        verify(screen.lang).send(screen.player, "board.rerolled");
        assertShows(screen.at(BoardMenu.REROLL), "board.reroll_left [count, 1]");
        assertFalse(screen.at(BoardMenu.REROLL).contains("board.reroll_confirm"));
        screen.click(BoardMenu.REROLL);
        screen.click(BoardMenu.REROLL);
        verify(screen.lang).send(screen.player, ContractOutcome.INSUFFICIENT_FUNDS.langKey());
        assertEquals(10, screen.money.of(Screen.ANA));
    }

    @Test
    void withNoRerollsLeftTheButtonDoesNothing() {
        screen.settings = Settings.contracts(YAML.replace("per-day: 2", "per-day: 0"));
        open();
        assertShows(screen.at(BoardMenu.REROLL), "contract.outcome.no_rerolls");
        screen.click(BoardMenu.REROLL);
        assertFalse(screen.at(BoardMenu.REROLL).contains("board.reroll_confirm"));
    }

    @Test
    void aFreeRerollNeedsNoSecondClick() {
        screen.settings = Settings.contracts(YAML.replace("price: 50", "price: 0"));
        open();
        assertFalse(screen.at(BoardMenu.REROLL).contains("board.reroll_price"));
        screen.click(BoardMenu.REROLL);
        verify(screen.lang).send(screen.player, "board.rerolled");
        assertEquals(List.of(), screen.money.calls);
    }

    @Test
    void anEmptyBoardSaysSo() {
        screen.settings = Settings.contracts("""
                boards: { campo: { daily: 1, weekly: 0, templates: [caza] } }
                templates:
                  caza: { type: HUNT, duration: 24h, rarity: nunca, variants: { v: { name: Caza, entity: ZOMBIE, amount: 1,
                    reward: { money: 1 } } } }
                weights: { nunca: 0 }
                """);
        open();
        assertShows(screen.at(22), "board.empty");
    }

    @Test
    void backReturnsToTheShopOnlyIfItCameFromThere() {
        open();
        screen.click(BoardMenu.BACK);
        verify(screen.player).closeInventory();

        TraderVisit visit = new TraderVisit(Screen.farmer("campo"), null);
        open("campo", visit);
        screen.click(BoardMenu.BACK);
        assertInstanceOf(ShopMenu.class, screen.current());

        screen.shop.reputation.set(Screen.ANA, Target.trader("farmer"), -900); // ya no quiere tratos
        open("campo", visit);
        screen.click(BoardMenu.BACK);
        assertInstanceOf(BoardMenu.class, screen.current());
        verify(screen.player, times(2)).closeInventory();
    }

    @Test
    void theShopOpensTheBoardOfItsTrader() {
        screen.open(() -> new ShopMenu(screen.player, screen.services, new TraderVisit(Screen.farmer("campo"), null), 0));
        assertShows(screen.at(ShopMenu.BOARD), "shop.board [board, &6Campo]");
        screen.click(ShopMenu.BOARD);
        assertInstanceOf(BoardMenu.class, screen.current());
        for (String none : new String[]{null, "no_existe"}) {
            screen.open(() -> new ShopMenu(screen.player, screen.services, new TraderVisit(Screen.farmer(none), null), 0));
            assertEquals("", screen.at(ShopMenu.BOARD));
            screen.click(ShopMenu.BOARD);
            assertInstanceOf(ShopMenu.class, screen.current());
        }
    }

    @Test
    void theContractsButtonOpensThem() {
        open();
        screen.click(BoardMenu.CONTRACTS);
        assertInstanceOf(ContractsMenu.class, screen.current());
    }

    @ParameterizedTest
    @EnumSource(value = ClickType.class, names = "LEFT", mode = EnumSource.Mode.EXCLUDE)
    void onlyLeftClickDoesSomething(ClickType click) {
        screen.settings = Settings.contracts(YAML.replace("price: 50", "price: 0"));
        open();
        for (int slot : new int[]{slotOf("Un saco"), BoardMenu.REROLL, BoardMenu.CONTRACTS, BoardMenu.BACK}) {
            screen.click(slot, click);
            assertInstanceOf(BoardMenu.class, screen.current());
        }
        verify(screen.lang, never()).send(eq(screen.player), any());
        verify(screen.player, never()).closeInventory();
    }
}
