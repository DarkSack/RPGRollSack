package com.sack.rpgroll.traders.gui;

import static com.sack.rpgroll.traders.gui.BoardMenuTest.assertShows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.FakeShops;
import com.sack.rpgroll.traders.fakes.Settings;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.item.OwnItems;
import com.sack.rpgroll.traders.stall.Shops;
import com.sack.rpgroll.traders.stall.Stall;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Los tres menús de un puesto: el del cliente, el de la cantidad y el del dueño. Mira Ana. */
class StallMenusTest {

    static final UUID BETO = new UUID(0, 2);

    final Screen screen = new Screen(BoardMenuTest.YAML);
    final FakeShops shops = new FakeShops();
    final UUID shop = shops.add(BETO, "&6Panes", line("pan", 5, 20), line("tarta", 30, 0), line("galleta", 1, -1));

    StallMenusTest() {
        when(screen.stalls.shops()).thenReturn(shops);
    }

    static Shops.Line line(String handle, double price, int stock) {
        return new Shops.Line(handle, Stacks.plain(Material.BREAD, 1), handle, price, stock);
    }

    /** El puesto de {@code owner} con esa tienda, y Ana lo pulsa. */
    Stall enter(UUID owner, UUID shop) {
        Stall stall = new Stall(UUID.randomUUID(), owner, shop, "world", 0, 64, 0, 0);
        when(screen.stalls.now(any())).thenReturn(Optional.of(stall));
        screen.withServer(() -> StallMenu.enter(screen.player, screen.services, stall));
        return stall;
    }

    // ---- quien compra

    @Test
    void theCustomerSeesWhatTheShopSells() {
        enter(BETO, shop);
        assertInstanceOf(StallMenu.class, screen.current());
        assertShows(screen.at(0), "BREAD", "shop.price_pay [price, 5.0 G]", "shop.remaining [count, 20]", "shop.click");
        assertShows(screen.at(1), "shop.sold_out_never");
        assertFalse(screen.at(1).contains("shop.click"), screen.at(1));
        assertFalse(screen.at(2).contains("shop.remaining"), "sin límite");
        screen.click(1);
        assertInstanceOf(StallMenu.class, screen.current(), "lo agotado no se elige");
    }

    @Test
    void aStallWithoutAShopDoesNotSellYet() {
        enter(BETO, null);
        enter(BETO, UUID.randomUUID()); // la borraron hace un momento
        verify(screen.player, never()).openInventory(any(org.bukkit.inventory.Inventory.class));
        verify(screen.lang, org.mockito.Mockito.times(2)).send(screen.player, "stall.not_selling");
    }

    @Test
    void aClosedOrEmptyShopSaysSo() {
        shops.close(shop);
        enter(BETO, shop);
        assertShows(screen.at(22), "stall.closed");
        assertFalse(screen.shown.containsKey(0));
        enter(BETO, shops.add(BETO, "Vacía"));
        assertShows(screen.at(22), "stall.empty");
    }

    void choose(int slot) {
        enter(BETO, shop);
        screen.click(slot);
        assertInstanceOf(StallBuyMenu.class, screen.current());
    }

    @Test
    void buysTheAmountAtThePriceSeen() {
        choose(0);
        assertShows(screen.at(StallBuyMenu.ITEM), "confirm.times [times, 1]", "5.0 G");
        screen.click(StallBuyMenu.EIGHT);
        assertShows(screen.at(StallBuyMenu.ITEM), "confirm.times [times, 8]", "40.0 G");
        screen.click(StallBuyMenu.CONFIRM);
        assertEquals(List.of("pan 8 a 5.0"), shops.bought);
        verify(screen.lang).send(screen.player, "stall.result.success");
        assertInstanceOf(StallMenu.class, screen.current());
    }

    /** Vuelve a la lista: si se quedara aquí, el segundo clic de un doble clic aceptaría el precio nuevo sin leerlo. */
    @Test
    void aNewPriceIsShownBeforeItIsPaid() {
        choose(0);
        shops.set(shop, line("pan", 6, 20));
        shops.answer = Shops.Result.PRICE_CHANGED;
        screen.click(StallBuyMenu.CONFIRM);
        assertEquals(List.of("pan 1 a 5.0"), shops.bought, "se pide al precio que vio");
        verify(screen.lang).send(screen.player, "stall.result.price_changed");
        assertInstanceOf(StallMenu.class, screen.current());
        assertShows(screen.at(0), "6.0 G");
    }

    @Test
    void choosingAnAmountShowsThePriceOfNow() {
        choose(0);
        shops.set(shop, line("pan", 6, 20));
        screen.click(StallBuyMenu.EIGHT);
        assertShows(screen.at(StallBuyMenu.ITEM), "48.0 G");
        screen.click(StallBuyMenu.CONFIRM);
        assertEquals(List.of("pan 8 a 6.0"), shops.bought);
    }

    @Test
    void neverMoreThanWhatIsLeft() {
        choose(0);
        screen.click(StallBuyMenu.SIXTY_FOUR);
        assertShows(screen.at(StallBuyMenu.ITEM), "[times, 20]");
        shops.set(shop, line("pan", 5, 3));
        screen.click(StallBuyMenu.EIGHT);
        assertShows(screen.at(StallBuyMenu.ITEM), "[times, 3]");
        shops.set(shop, line("galleta", 1, -1));
        choose(0);
        screen.click(StallBuyMenu.SIXTY_FOUR);
        assertShows(screen.at(StallBuyMenu.ITEM), "[times, 64]");
    }

    @Test
    void whatIsTakenOffSaleWhileLookingIsGone() {
        choose(0);
        shops.set(shop);
        screen.click(StallBuyMenu.EIGHT);
        verify(screen.lang).send(screen.player, "stall.result.gone");
        assertInstanceOf(StallMenu.class, screen.current());
        assertTrue(shops.bought.isEmpty());
    }

    @Test
    void aDoubleClickBuysOnce() {
        choose(0);
        screen.click(StallBuyMenu.CONFIRM);
        screen.click(StallBuyMenu.CONFIRM);
        assertEquals(1, shops.bought.size());
    }

    @ParameterizedTest
    @EnumSource(value = ClickType.class, names = {"LEFT"}, mode = EnumSource.Mode.EXCLUDE)
    void onlyLeftClickBuys(ClickType click) {
        choose(0);
        screen.click(StallBuyMenu.CONFIRM, click);
        assertTrue(shops.bought.isEmpty());
    }

    @Test
    void backGoesToTheListAndCloseCloses() {
        choose(0);
        screen.click(StallBuyMenu.BACK);
        assertInstanceOf(StallMenu.class, screen.current());
        screen.click(StallMenu.CLOSE);
        verify(screen.player).closeInventory();
    }

    // ---- su dueño

    @Test
    void theOwnerChoosesWhichShopItShows() {
        UUID tools = shops.add(Screen.ANA, "Herramientas", line("pico", 50, 2));
        UUID old = shops.add(Screen.ANA, "Sobras");
        shops.close(old);
        Stall stall = enter(Screen.ANA, tools);
        assertInstanceOf(StallOwnerMenu.class, screen.current());
        assertShows(screen.at(0), "BARREL", "Herramientas", "stall.shop_lines [count, 1]", "stall.shop_chosen", "(brilla)");
        assertShows(screen.at(1), "Sobras", "stall.shop_closed", "stall.shop_click");
        assertFalse(screen.shown.containsKey(2), "la de Beto no sale");
        when(screen.stalls.choose(stall, old)).thenReturn(true);
        screen.click(1);
        verify(screen.stalls).choose(stall, old);
        verify(screen.lang).send(screen.player, "stall.chosen", "shop", "Sobras");
        screen.click(0); // el puesto ya no estaba, o la tienda se borró
        verify(screen.lang).send(screen.player, "stall.not_chosen");
    }

    @Test
    void withoutShopsTheOwnerIsToldHowToMakeOne() {
        enter(Screen.ANA, null);
        assertShows(screen.at(22), "stall.no_shops");
    }

    @Test
    void theOwnerCanLookAsACustomer() {
        enter(Screen.ANA, shops.add(Screen.ANA, "Herramientas", line("pico", 50, 2)));
        screen.click(StallOwnerMenu.AS_CUSTOMER);
        assertInstanceOf(StallMenu.class, screen.current());
        enter(Screen.ANA, null);
        screen.click(StallOwnerMenu.AS_CUSTOMER);
        verify(screen.lang).send(screen.player, "stall.not_selling");
        assertInstanceOf(StallOwnerMenu.class, screen.current());
    }

    @Test
    void theOwnerTakesTheStallBack() {
        screen.own = Settings.items("items: { puesto: { kind: POST, material: BARREL } }");
        Stall stall = enter(Screen.ANA, null);
        when(screen.stalls.pickUp(stall)).thenReturn(Optional.of("puesto"), Optional.empty());
        screen.click(StallOwnerMenu.PICK_UP);
        assertEquals(Optional.of("puesto"), OwnItems.id(screen.bag[0]));
        verify(screen.player).closeInventory();
        screen.click(StallOwnerMenu.PICK_UP); // un doble clic no da otro
        assertNull(screen.bag[1]);
    }

    @Test
    void withItsChestOnItIsNotPickedUp() {
        Stall stall = new Stall(UUID.randomUUID(), Screen.ANA, null, "world", 0, 64, 0, 0, org.bukkit.block.BlockFace.UP);
        when(screen.stalls.now(any())).thenReturn(Optional.of(stall));
        screen.withServer(() -> StallMenu.enter(screen.player, screen.services, stall));
        screen.click(StallOwnerMenu.PICK_UP);
        verify(screen.lang).send(screen.player, "stall.chest_first");
        verify(screen.stalls, never()).pickUp(any());
    }

    /** Alguien lo quitó con el menú abierto. */
    @Test
    void aStallThatIsGoneClosesItsMenu() {
        enter(Screen.ANA, shops.add(Screen.ANA, "Herramientas"));
        when(screen.stalls.now(any())).thenReturn(Optional.empty());
        screen.click(0);
        verify(screen.stalls, never()).choose(any(), eq(shop));
        verify(screen.player).closeInventory();
    }
}
