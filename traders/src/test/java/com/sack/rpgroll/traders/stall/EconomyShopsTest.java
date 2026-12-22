package com.sack.rpgroll.traders.stall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.economy.currency.Currency;
import com.sack.rpgroll.economy.currency.CurrencyManager;
import com.sack.rpgroll.economy.shop.PlayerShop;
import com.sack.rpgroll.economy.shop.ShopListing;
import com.sack.rpgroll.economy.shop.ShopManager;
import com.sack.rpgroll.economy.shop.ShopPurchaseResult;
import com.sack.rpgroll.economy.shop.ShopStore;
import com.sack.rpgroll.economy.tax.TaxEngine;
import com.sack.rpgroll.economy.tax.TaxResult;
import com.sack.rpgroll.economy.wallet.EconomyResult;
import com.sack.rpgroll.economy.wallet.WalletService;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.stall.Shops.Result;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Comprar en una tienda de Economy de verdad, con la cartera simulada. */
class EconomyShopsTest {

    static final UUID ANA = new UUID(0, 1);
    static final UUID BETO = new UUID(0, 2);

    final WalletService wallet = mock(WalletService.class);
    final TaxEngine tax = mock(TaxEngine.class);
    final CurrencyManager currencies = mock(CurrencyManager.class);
    final ShopManager manager = new ShopManager(mock(ShopStore.class), wallet, tax);
    boolean ready = true;
    final EconomyShops shops = new EconomyShops(() -> ready, () -> manager, () -> currencies);
    final PlayerShop shop = manager.create(ANA, "Panes", "gold");
    final ShopListing bread = listing(Material.BREAD, 5, 20);
    final Player beto = mock(Player.class);
    final PlayerInventory inventory = mock(PlayerInventory.class);

    EconomyShopsTest() {
        shop.listings().add(bread);
        when(beto.getUniqueId()).thenReturn(BETO);
        when(beto.getInventory()).thenReturn(inventory);
        when(inventory.getStorageContents()).thenReturn(new ItemStack[36]);
        when(wallet.withdraw(any(), anyString(), anyDouble(), any(), anyString())).thenReturn(EconomyResult.SUCCESS);
        when(wallet.deposit(any(), anyString(), anyDouble(), any(), anyString())).thenReturn(EconomyResult.SUCCESS);
        when(tax.quote(any(), anyString(), anyDouble())).thenAnswer(i -> TaxResult.none(i.getArgument(2)));
    }

    static ShopListing listing(Material type, double price, int stock) {
        ItemStack unit = Stacks.plain(type, 1);
        when(unit.asOne()).thenReturn(unit);
        return new ShopListing(unit, type.name(), price, stock);
    }

    Result buy(double seen, int quantity) {
        return shops.buy(beto, shop.id(), bread, seen, quantity);
    }

    void paid(double amount) {
        verify(wallet).withdraw(eq(BETO), eq("gold"), eq(amount), any(), anyString());
    }

    void nothingPaid() {
        verify(wallet, never()).withdraw(any(), anyString(), anyDouble(), any(), anyString());
        assertEquals(20, bread.stock());
    }

    @Test
    void showsWhatEconomyHas() {
        Shops.Shop seen = shops.shop(shop.id()).orElseThrow();
        assertEquals(List.of(shop.id()), shops.of(ANA).stream().map(Shops.Shop::id).toList());
        assertEquals(List.of(), shops.of(BETO));
        assertEquals(Optional.empty(), shops.shop(UUID.randomUUID()));
        assertEquals("Panes", seen.name());
        assertEquals(ANA, seen.owner());
        assertTrue(seen.open());
        Shops.Line line = seen.lines().getFirst();
        assertEquals(List.of("BREAD", 5.0, 20), List.of(line.name(), line.price(), line.stock()));
        shop.setOpen(false);
        assertFalse(shops.shop(shop.id()).orElseThrow().open());
    }

    /** Economy se está recargando: su API lanza una excepción, y eso no es que la tienda se borrara. */
    @Test
    void notReadyIsNotEmpty() {
        ready = false;
        assertFalse(shops.ready());
        assertEquals(List.of(), shops.of(ANA));
        assertEquals(Optional.empty(), shops.shop(shop.id()));
        assertEquals(Result.GONE, buy(5, 1));
        nothingPaid();
    }

    @Test
    void buysAtThePriceSeen() {
        assertEquals(Result.SUCCESS, buy(5, 8));
        paid(40);
        assertEquals(12, bread.stock());
    }

    @Test
    void neverChargesMoreThanWasSeen() {
        bread.setUnitPrice(6);
        assertEquals(Result.PRICE_CHANGED, buy(5, 8));
        nothingPaid();
    }

    @Test
    void aLowerPriceIsCharged() {
        bread.setUnitPrice(4);
        assertEquals(Result.SUCCESS, buy(5, 8));
        paid(32);
    }

    @Test
    void whatIsNoLongerForSaleIsNotSold() {
        assertEquals(Result.OUT_OF_STOCK, buy(5, 21));
        shop.setOpen(false);
        assertEquals(Result.CLOSED, buy(5, 1));
        shop.setOpen(true);
        shop.listings().remove(bread);
        assertEquals(Result.GONE, buy(5, 1));
        shop.listings().add(bread);
        manager.delete(shop.id());
        assertEquals(Result.GONE, buy(5, 1));
        nothingPaid();
    }

    @Test
    void saysWhatEconomyRefused() {
        when(wallet.withdraw(any(), anyString(), anyDouble(), any(), anyString()))
                .thenReturn(EconomyResult.INSUFFICIENT_FUNDS);
        assertEquals(Result.NO_MONEY, buy(5, 1));
        when(wallet.withdraw(any(), anyString(), anyDouble(), any(), anyString())).thenReturn(EconomyResult.SUCCESS);
        when(wallet.deposit(eq(ANA), anyString(), anyDouble(), any(), anyString())).thenReturn(EconomyResult.LIMIT_EXCEEDED);
        assertEquals(Result.SELLER_UNAVAILABLE, buy(5, 1));
        assertEquals(20, bread.stock());
        ShopManager busy = mock(ShopManager.class); // mirar si cabe pide un servidor
        when(busy.get(shop.id())).thenReturn(Optional.of(shop));
        when(busy.buy(beto, shop, bread, 1)).thenReturn(ShopPurchaseResult.INVENTORY_FULL);
        assertEquals(Result.FULL, new EconomyShops(() -> true, () -> busy, () -> currencies)
                .buy(beto, shop.id(), bread, 5, 1));
    }

    @Test
    void pricesUseTheCurrencyOfTheShop() {
        when(currencies.get("gold")).thenReturn(Optional.of(
                new Currency("gold", "Oro", "G", 0, "GOLD_INGOT", "&6", 0, 1e9, null, 1, true)));
        assertEquals(currencies.get("gold").orElseThrow().format(40), shops.price(shop.id(), 40));
        assertEquals("40.00", shops.price(UUID.randomUUID(), 40), "borrada mientras se miraba");
    }

    /** El nombre lo escribe un jugador y lo leen todos encima del comerciante: colores sí; clics, fuentes y saltos no. */
    @Test
    void aShopNameKeepsItsColoursAndNothingElse() {
        assertEquals("&aPanes &lde Ana", named("&aPanes &lde Ana"));
        assertEquals("&cPanes", named("<red>Panes"));
        for (String bad : List.of("<click:run_command:'/op Eve'>Panes</click>", "<hover:show_text:'x'>Panes</hover>",
                "<font:rpgroll_traders:menus>Panes</font>", "<insert:x>Panes", "Pan<newline>es",
                "&aPa\\<click:run_command:'/op Eve'>nes", "<<red>click:run_command:'/op Eve'>Panes")) {
            var shown = com.sack.rpgroll.util.ComponentUtils.parse(named(bad));
            assertPlain(shown, bad);
        }
        String longest = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(com.sack.rpgroll.util.ComponentUtils.parse(named("&a" + "x".repeat(250))));
        assertEquals("x".repeat(40) + "…", longest);
    }

    private String named(String name) {
        shop.setName(name);
        return shops.shop(shop.id()).orElseThrow().name();
    }

    private static void assertPlain(net.kyori.adventure.text.Component c, String from) {
        assertTrue(c instanceof net.kyori.adventure.text.TextComponent t && !t.content().contains("\n"), from);
        assertEquals(null, c.clickEvent(), from);
        assertEquals(null, c.hoverEvent(), from);
        assertEquals(null, c.font(), from);
        assertEquals(null, c.insertion(), from);
        c.children().forEach(child -> assertPlain(child, from));
    }
}
