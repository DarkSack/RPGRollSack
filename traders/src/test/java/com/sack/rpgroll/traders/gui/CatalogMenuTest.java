package com.sack.rpgroll.traders.gui;

import static com.sack.rpgroll.traders.gui.BoardMenuTest.assertShows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.reputation.Target;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** El catálogo, lo que ofrece cada uno y el comparador. */
class CatalogMenuTest {

    final Screen screen = new Screen(BoardMenuTest.YAML);

    TraderDef trader(String id) {
        return screen.shop.registry.trader(id).orElseThrow();
    }

    void visit(String... ids) {
        for (String id : ids) {
            screen.shop.reputation.greeted(Screen.ANA, trader(id));
        }
    }

    void catalog() {
        screen.open(() -> new CatalogMenu(screen.player, screen.services, 0));
    }

    @Test
    void onlyTheVisitedOnesByName() {
        visit("farmer", "cave_goblin");
        screen.shop.reputation.set(Screen.ANA, Target.trader("blacksmith"), 50);
        catalog();
        assertShows(screen.at(0), "Goblin de veta", "shop.reputation [level, ", "catalog.click");
        assertShows(screen.at(1), "Granjero de surco");
        assertFalse(screen.shown.containsKey(2), screen.shown.toString());
        assertShows(screen.at(0), "RAW_IRON");
        assertShows(screen.at(1), "WHEAT");
    }

    static TraderDef withIcon(TraderDef t, String icon) {
        return new TraderDef(t.id(), t.displayName(), t.category(), t.faction(), t.level(), t.stock(), t.tradeIds(),
                t.rotation(), t.dialogue(), t.body(), t.fallbackBody(), t.spawn(), t.board(), t.talk(), t.biomeBodies(),
                t.enabled(), icon == null ? null : ItemRef.parse(icon));
    }

    /** Su icono en el catálogo, el editor y el comparador; sin él, o si no existe, su primer producto. */
    @Test
    void itsOwnIcon() {
        for (String[] each : new String[][]{{"anvil", "ANVIL"}, {null, "WHEAT"}, {"mueble:no_existe", "WHEAT"}}) {
            screen.shop.put(withIcon(trader("farmer"), each[0]));
            visit("farmer");
            catalog();
            assertShows(screen.at(0), each[1] + "|");
            screen.open(() -> new AdminMenu(screen.player, screen.services, 0));
            assertTrue(screen.shown.values().stream().anyMatch(i -> i.startsWith(each[1] + "|") && i.contains("[id, farmer]")),
                    screen.shown.toString());
            screen.open(() -> new CompareMenu(screen.player, screen.services, ItemRef.parse("wheat"), Direction.BUY_FROM_PLAYER,
                    null, () -> { }));
            assertShows(screen.at(0), each[1] + "|");
        }
    }

    @Test
    void withNobodyThereIsANotice() {
        catalog();
        assertShows(screen.at(22), "catalog.empty");
    }

    @Test
    void aHostileOneSaysSo() {
        visit("farmer");
        screen.shop.reputation.set(Screen.ANA, Target.trader("farmer"), -900);
        catalog();
        assertShows(screen.at(0), "shop.hostile");
    }

    /** En el mundo cada ejemplar puede tener lo suyo: desde lejos no se dice cuánto queda ni se compra. */
    @Test
    void itsOffersWithoutStockNorBuying() {
        visit("farmer");
        catalog();
        screen.click(0);
        assertInstanceOf(OffersMenu.class, screen.current());
        assertShows(screen.at(0), "shop.you_give", "shop.price_get", "compare.click");
        assertFalse(screen.at(0).contains("shop.remaining"), screen.at(0));
        assertFalse(screen.at(0).contains("shop.click"), screen.at(0));
        screen.click(0);
        assertInstanceOf(CompareMenu.class, screen.current());
        screen.click(PagedMenu.BACK);
        assertInstanceOf(OffersMenu.class, screen.current());
        screen.click(PagedMenu.BACK);
        assertInstanceOf(CatalogMenu.class, screen.current());
        screen.click(PagedMenu.BACK);
        assertInstanceOf(HubMenu.class, screen.current());
    }

    @Test
    void comparingTellsWhoAndThePricePerUnit() {
        visit("farmer");
        ItemRef wheat = ItemRef.parse("wheat");
        screen.open(() -> new CompareMenu(screen.player, screen.services, wheat, Direction.BUY_FROM_PLAYER, null, () -> { }));
        assertShows(screen.at(0), "Granjero de surco", "compare.per_unit [price, ");
        assertEquals(2, screen.shown.size());
    }

    /** Quien llega por un comando o un NPC sin haber entrado nunca ve al menos dónde está. */
    @Test
    void whereOneIsShoppingIsAlwaysCompared() {
        TraderVisit here = new TraderVisit(trader("farmer"), null);
        screen.open(() -> new CompareMenu(screen.player, screen.services, ItemRef.parse("wheat"), Direction.BUY_FROM_PLAYER,
                here, () -> { }));
        assertShows(screen.at(0), "Granjero de surco");
    }

    @Test
    void theConfirmationOpensItAndComesBackWithANewQuote() {
        TraderVisit here = new TraderVisit(trader("farmer"), null);
        screen.open(() -> new ConfirmMenu(screen.player, screen.services, here, Fixtures.trade("farmer_wheat")));
        screen.click(ConfirmMenu.COMPARE);
        assertInstanceOf(CompareMenu.class, screen.current());
        screen.click(PagedMenu.BACK);
        assertInstanceOf(ConfirmMenu.class, screen.current());
    }

    @Test
    void theHubOpensIt() {
        screen.open(() -> new HubMenu(screen.player, screen.services));
        screen.click(HubMenu.CATALOG);
        assertInstanceOf(CatalogMenu.class, screen.current());
    }

    @ParameterizedTest
    @EnumSource(value = ClickType.class, names = "LEFT", mode = EnumSource.Mode.EXCLUDE)
    void onlyLeftClick(ClickType click) {
        visit("farmer");
        catalog();
        screen.click(0, click);
        screen.click(PagedMenu.BACK, click);
        assertInstanceOf(CatalogMenu.class, screen.current());
    }

    @Test
    void pagesTurn() {
        TraderDef t = Fixtures.trader("farmer");
        for (int i = 10; i < 56; i++) {
            TraderDef other = new TraderDef("t" + i, "T" + i, t.category(), null, 1, t.stock(), t.tradeIds(), null, t.dialogue(),
                    t.body(), t.fallbackBody(), null, null);
            screen.shop.put(other);
            screen.shop.reputation.greeted(Screen.ANA, other);
        }
        catalog();
        assertFalse(screen.shown.containsKey(PagedMenu.PREVIOUS));
        screen.click(PagedMenu.NEXT);
        assertTrue(screen.at(0).contains("T55"), screen.at(0));
        assertFalse(screen.shown.containsKey(PagedMenu.NEXT));
        screen.click(PagedMenu.PREVIOUS);
        assertTrue(screen.at(0).contains("T10"), screen.at(0));
    }
}
