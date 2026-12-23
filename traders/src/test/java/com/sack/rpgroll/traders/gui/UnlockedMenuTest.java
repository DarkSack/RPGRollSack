package com.sack.rpgroll.traders.gui;

import static com.sack.rpgroll.traders.gui.BoardMenuTest.assertShows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.model.Requirement;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TradeKind;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.reputation.Target;
import org.junit.jupiter.api.Test;

class UnlockedMenuTest {

    final Screen screen = new Screen(BoardMenuTest.YAML);

    UnlockedMenuTest() {
        visit("farmer");
    }

    void visit(String id) {
        screen.shop.reputation.greeted(Screen.ANA, screen.shop.registry.trader(id).orElseThrow());
    }

    void requires(String trade, TradeKind kind, Requirement r) {
        TradeDef t = Fixtures.trade(trade);
        screen.shop.put(new TradeDef(t.id(), t.direction(), t.costs(), t.result(), t.maxUses(), t.rarity(), kind, t.price(),
                t.stock(), t.special(), r, t.reputation()));
    }

    void open() {
        screen.open(() -> new UnlockedMenu(screen.player, screen.services, 0));
    }

    static Requirement known() {
        return new Requirement("known", null, null, null);
    }

    @Test
    void whatIsMissingGoesGreyAndWhatIsMetInColour() {
        requires("farmer_wheat", TradeKind.REPEATABLE, known());
        open();
        assertShows(screen.at(0), "GRAY_DYE", "history.with [trader, ", "shop.needs_reputation [level, ");
        screen.shop.reputation.set(Screen.ANA, Target.trader("farmer"), 250);
        open();
        assertShows(screen.at(0), "WHEAT", "unlocked.open");
        assertFalse(screen.at(0).contains("shop.needs_reputation"), screen.at(0));
    }

    @Test
    void theSeasonIsNamed() {
        requires("farmer_wheat", TradeKind.REPEATABLE, new Requirement(null, null, null, null, java.util.Set.of("winter", "nevada")));
        open();
        assertShows(screen.at(0), "GRAY_DYE", "shop.needs_season [season, ");
        screen.shop.season = java.util.Optional.of("winter");
        open();
        assertShows(screen.at(0), "WHEAT", "unlocked.open");
    }

    /** Los de la rotación también, aunque hoy no toquen. */
    @Test
    void theWholeRotationCounts() {
        for (String id : new String[]{"farmer_carrot", "farmer_potato", "farmer_beetroot", "farmer_bread"}) {
            requires(id, TradeKind.REPEATABLE, known());
        }
        open();
        assertEquals(5, screen.shown.size(), screen.shown.toString());
    }

    @Test
    void aHiddenOneIsNotNamedUntilItIsMet() {
        requires("farmer_wheat", TradeKind.UNLOCKABLE, known());
        open();
        assertShows(screen.at(22), "unlocked.empty");
        screen.shop.reputation.set(Screen.ANA, Target.trader("farmer"), 250);
        open();
        assertShows(screen.at(0), "unlocked.open");
    }

    @Test
    void whatAsksForNothingOrIsFromAStrangerIsNotListed() {
        requires("cave_goblin_iron", TradeKind.REPEATABLE, known());
        open();
        assertShows(screen.at(22), "unlocked.empty");
    }

    @Test
    void theHubOpensIt() {
        screen.open(() -> new HubMenu(screen.player, screen.services));
        screen.click(HubMenu.UNLOCKED);
        assertInstanceOf(UnlockedMenu.class, screen.current());
        screen.click(PagedMenu.BACK);
        assertTrue(screen.current() instanceof HubMenu);
    }
}
