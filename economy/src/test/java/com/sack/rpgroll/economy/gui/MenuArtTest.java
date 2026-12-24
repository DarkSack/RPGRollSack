package com.sack.rpgroll.economy.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

/** Los fondos (tools/economy/menus.py) viajan en el jar, y sus botones están donde los pone cada menú. */
public class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_economy/";
    private static final int RIM = 0xFFEEC66A;

    @Test
    void theShopsDrawTheirButtonsAndHoles() throws IOException {
        assertMenu(ServerShopGUI.BACKGROUND, ServerShopGUI.SIZE, ServerShopGUI.CONTENT, ServerShopGUI.BALANCE,
                ServerShopGUI.CLOSE);
        assertMenu(ServerShopCategoryGUI.BACKGROUND, ServerShopCategoryGUI.SIZE, ServerShopCategoryGUI.PER_PAGE,
                ServerShopCategoryGUI.BACK, ServerShopCategoryGUI.BALANCE, ServerShopCategoryGUI.CLOSE);
        assertMenu(ShopListGUI.BACKGROUND, ShopListGUI.SIZE, 36, ShopListGUI.MY_SHOP_SLOT, ShopListGUI.CLOSE_SLOT);
        assertMenu(ShopViewGUI.BACKGROUND, ShopViewGUI.SIZE, 36, ShopViewGUI.BACK_SLOT);
        assertMenu(ShopManageGUI.BACKGROUND, ShopManageGUI.SIZE, 36, ShopManageGUI.ADD_HELD_SLOT,
                ShopManageGUI.RENAME_SLOT, ShopManageGUI.TOGGLE_OPEN_SLOT, ShopManageGUI.BACK_SLOT);
    }

    @Test
    void theAuctionHouseDrawsItsButtonsAndHoles() throws IOException {
        assertMenu(AuctionHouseGUI.BACKGROUND, 54, AuctionHouseGUI.PAGE_SIZE, AuctionHouseGUI.CATEGORY,
                AuctionHouseGUI.SORT, AuctionHouseGUI.SEARCH, AuctionHouseGUI.SELL, AuctionHouseGUI.MINE,
                AuctionHouseGUI.COLLECT, AuctionHouseGUI.CLOSE);
        assertMenu(AuctionMineGUI.BACKGROUND, 54, AuctionHouseGUI.PAGE_SIZE, AuctionMineGUI.BACK);
        assertMenu(AuctionCollectGUI.BACKGROUND, 54, AuctionHouseGUI.PAGE_SIZE, AuctionCollectGUI.BACK,
                AuctionCollectGUI.ALL);
        assertMenu(AuctionConfirmGUI.BACKGROUND, 27, 0, AuctionConfirmGUI.CONFIRM, AuctionConfirmGUI.ITEM,
                AuctionConfirmGUI.CANCEL);
    }

    @Test
    void theBankAndTheCompaniesDrawTheirButtonsAndHoles() throws IOException {
        assertMenu(BankGUI.BACKGROUND, BankGUI.SIZE, 36, BankGUI.NEW_SLOT, BankGUI.CLOSE_SLOT);
        assertMenu(BankAccountDetailGUI.BACKGROUND, BankAccountDetailGUI.SIZE, 0, BankAccountDetailGUI.DEPOSIT_SLOT,
                BankAccountDetailGUI.WITHDRAW_SLOT, BankAccountDetailGUI.LOAN_REQUEST_SLOT,
                BankAccountDetailGUI.LOAN_PAY_SLOT, BankAccountDetailGUI.RENAME_SLOT, BankAccountDetailGUI.BACK_SLOT);
        assertMenu(CompanyListGUI.BACKGROUND, CompanyListGUI.SIZE, 36, CompanyListGUI.FOUND_SLOT,
                CompanyListGUI.CLOSE_SLOT);
        assertMenu(CompanyDetailGUI.BACKGROUND, CompanyDetailGUI.SIZE, 0, CompanyDetailGUI.DEPOSIT_SLOT,
                CompanyDetailGUI.WITHDRAW_SLOT, CompanyDetailGUI.HIRE_SLOT, CompanyDetailGUI.FIRE_SLOT,
                CompanyDetailGUI.PAY_SALARIES_SLOT, CompanyDetailGUI.DISBAND_SLOT, CompanyDetailGUI.BACK_SLOT);
    }

    @Test
    void theStudioDrawsItsButtonsAndHoles() throws IOException {
        assertMenu(EconomyAdminHubGUI.BACKGROUND, EconomyAdminHubGUI.SIZE, 0, EconomyAdminHubGUI.CURRENCIES_SLOT,
                EconomyAdminHubGUI.MARKET_SLOT, EconomyAdminHubGUI.TAX_SLOT, EconomyAdminHubGUI.CLOSE_SLOT);
        assertMenu(CurrencyBrowserGUI.BACKGROUND, CurrencyBrowserGUI.SIZE, CurrencyBrowserGUI.LIST_SLOTS,
                CurrencyBrowserGUI.NEW_SLOT, CurrencyBrowserGUI.BACK_SLOT);
        assertMenu(MarketBrowserGUI.BACKGROUND, MarketBrowserGUI.SIZE, MarketBrowserGUI.LIST_SLOTS,
                MarketBrowserGUI.NEW_SLOT, MarketBrowserGUI.BACK_SLOT);
        assertMenu(TaxBrowserGUI.BACKGROUND, TaxBrowserGUI.SIZE, TaxBrowserGUI.LIST_SLOTS, TaxBrowserGUI.NEW_SLOT,
                TaxBrowserGUI.BACK_SLOT);
        assertMenu(CurrencyEditorGUI.BACKGROUND, CurrencyEditorGUI.SIZE, 0, CurrencyEditorGUI.NAME_SLOT,
                CurrencyEditorGUI.SYMBOL_SLOT, CurrencyEditorGUI.DECIMALS_SLOT, CurrencyEditorGUI.ICON_SLOT,
                CurrencyEditorGUI.COLOR_SLOT, CurrencyEditorGUI.MIN_BALANCE_SLOT, CurrencyEditorGUI.MAX_BALANCE_SLOT,
                CurrencyEditorGUI.PERMISSION_SLOT, CurrencyEditorGUI.EXCHANGE_RATE_SLOT, CurrencyEditorGUI.IS_BASE_SLOT,
                CurrencyEditorGUI.DELETE_SLOT, CurrencyEditorGUI.BACK_SLOT);
        assertMenu(MarketEditorGUI.BACKGROUND, MarketEditorGUI.SIZE, 0, MarketEditorGUI.NAME_SLOT,
                MarketEditorGUI.ICON_SLOT, MarketEditorGUI.CURRENCY_SLOT, MarketEditorGUI.CATEGORY_SLOT,
                MarketEditorGUI.BASE_PRICE_SLOT, MarketEditorGUI.MIN_PRICE_SLOT, MarketEditorGUI.MAX_PRICE_SLOT,
                MarketEditorGUI.SUPPLY_WEIGHT_SLOT, MarketEditorGUI.DEMAND_WEIGHT_SLOT, MarketEditorGUI.VOLATILITY_SLOT,
                MarketEditorGUI.RECOVERY_RATE_SLOT, MarketEditorGUI.DELETE_SLOT, MarketEditorGUI.BACK_SLOT);
        assertMenu(TaxEditorGUI.BACKGROUND, TaxEditorGUI.SIZE, 0, TaxEditorGUI.NAME_SLOT, TaxEditorGUI.TYPE_SLOT,
                TaxEditorGUI.RATE_SLOT, TaxEditorGUI.APPLIES_TO_SLOT, TaxEditorGUI.ENABLED_SLOT,
                TaxEditorGUI.DELETE_SLOT, TaxEditorGUI.BACK_SLOT);
    }

    /** Las placas están en {@code plates} y en ninguna otra casilla, y las {@code holes} primeras tienen hueco. */
    public static void assertMenu(String id, int size, int holes, int... plates) throws IOException {
        assertNotNull(MenuArtTest.class.getResource(BASE + "font/menus/" + id + ".json"), id + ": falta su fuente");
        URL file = MenuArtTest.class.getResource(BASE + "textures/menus/" + id + ".png");
        assertNotNull(file, id + ": falta su dibujo");
        BufferedImage image = ImageIO.read(file);
        assertEquals(176, image.getWidth());
        assertEquals(114 + size * 2, image.getHeight(), id + ": un alto que no es el del menú descuadra el dibujo");
        int hole = image.getRGB(12, 30 + size * 2 + 12); // una casilla del inventario: todas son del mismo color
        for (int slot = 0; slot < size; slot++) {
            int current = slot;
            int x = 7 + slot % 9 * 18;
            int y = 17 + slot / 9 * 18;
            assertEquals(Arrays.stream(plates).anyMatch(s -> s == current), plate(image, x, y),
                    id + ", placa en la casilla " + slot);
            if (slot < holes) {
                assertEquals(hole, image.getRGB(x + 5, y + 12), id + ", hueco en la casilla " + slot);
            }
        }
    }

    /** El marco mide dos píxeles; la placa de al lado puede tapar uno, así que vale verlo entero por un lado. */
    private static boolean plate(BufferedImage image, int x, int y) {
        return rim(image, x, y + 9) && rim(image, x + 1, y + 9)
                || rim(image, x + 17, y + 9) && rim(image, x + 18, y + 9)
                || rim(image, x + 3, y + 1) && rim(image, x + 14, y + 1);
    }

    private static boolean rim(BufferedImage image, int x, int y) {
        return image.getRGB(x, y) == RIM;
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/economy"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith("GUI.java") || f.endsWith("BuyerMenu.java"))
                    .toList();
            assertEquals(21, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("EconomyMenus.title(BACKGROUND,"), menu + ": sin fondo dibujado");
            }
        }
    }

    @Test
    void everythingElseThePackNeedsIsInTheJar() {
        for (String model : List.of("invisible", EconomyMenus.PREVIOUS, EconomyMenus.NEXT, "on", "off", "box", "box_full",
                "sell", "sell_off")) {
            assertNotNull(getClass().getResource(BASE + "items/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(BASE + "models/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(BASE + "textures/item/menus/" + model + ".png"), model);
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
