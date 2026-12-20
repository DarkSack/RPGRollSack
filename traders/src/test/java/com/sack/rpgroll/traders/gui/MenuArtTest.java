package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;

/** Los fondos dibujados viajan en el jar (tools/traders/menus.py) y solo se usan si SackResourcePack los sirve. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_traders/";

    /** Un alto que no es el del menú descuadra el dibujo con las casillas. */
    @ParameterizedTest
    @CsvSource({ShopMenu.ID + ",6", ConfirmMenu.ID + ",3", HubMenu.ID + ",3", MailboxMenu.ID + ",6",
            ReputationMenu.ID + ",6", BoardMenu.ID + ",6", ContractsMenu.ID + ",3", ContractMenu.ID + ",3",
            HistoryMenu.ID + ",6", CatalogMenu.ID + ",6", OffersMenu.ID + ",6", CompareMenu.ID + ",6",
            UnlockedMenu.ID + ",6", TalkMenu.ID + ",3", AdminMenu.ID + ",6", AdminTraderMenu.ID + ",3",
            AdminTradesMenu.ID + ",6", AdminTradeMenu.ID + ",6", MonitorMenu.ID + ",6"})
    void everyMenuIsDrawnAtItsSize(String id, int rows) throws IOException {
        assertNotNull(getClass().getResource(BASE + "font/menus/" + id + ".json"), id + ": falta su fuente");
        assertNotNull(getClass().getResource(BASE + "textures/menus/" + id + ".png"), id + ": falta su dibujo");
        BufferedImage image = ImageIO.read(getClass().getResource(BASE + "textures/menus/" + id + ".png"));
        assertEquals(176, image.getWidth());
        assertEquals(114 + rows * 18, image.getHeight());
    }

    /** Si una casilla cambia en el menú y no en el dibujo, el jugador pulsaría al lado del botón. */
    @Test
    void theButtonsAreDrawnWhereTheMenusPutThem() throws IOException {
        assertDrawn(ShopMenu.ID, ShopMenu.PREVIOUS, ShopMenu.CLOSE, ShopMenu.NEXT);
        assertDrawn(ConfirmMenu.ID, ConfirmMenu.OFFER, ConfirmMenu.ONE, ConfirmMenu.EIGHT, ConfirmMenu.SIXTY_FOUR,
                ConfirmMenu.MAX, ConfirmMenu.CONFIRM, ConfirmMenu.CANCEL, ConfirmMenu.COMPARE);
        assertDrawn(HubMenu.ID, HubMenu.MAILBOX, HubMenu.REPUTATION, HubMenu.CONTRACTS, HubMenu.HISTORY,
                HubMenu.CATALOG, HubMenu.UNLOCKED);
        for (String id : List.of(CatalogMenu.ID, OffersMenu.ID, CompareMenu.ID, UnlockedMenu.ID)) {
            assertDrawn(id, PagedMenu.PREVIOUS, PagedMenu.BACK, PagedMenu.NEXT);
        }
        assertDrawn(AdminMenu.ID, PagedMenu.PREVIOUS, AdminMenu.CREATE, PagedMenu.BACK, AdminMenu.MONITOR,
                PagedMenu.NEXT);
        assertDrawn(MonitorMenu.ID, PagedMenu.PREVIOUS, MonitorMenu.SUMMARY, PagedMenu.BACK, PagedMenu.NEXT);
        assertDrawn(AdminTraderMenu.ID, AdminTraderMenu.INFO, AdminTraderMenu.NAME, AdminTraderMenu.FACTION,
                AdminTraderMenu.BOARD, AdminTraderMenu.TRADES, AdminTraderMenu.PLACE, AdminTraderMenu.RESTOCK,
                AdminTraderMenu.ENABLED, AdminTraderMenu.BACK);
        assertDrawn(AdminTradesMenu.ID, PagedMenu.PREVIOUS, AdminTradesMenu.ADD, PagedMenu.BACK, AdminTradesMenu.NEW,
                PagedMenu.NEXT);
        assertDrawn(AdminTradeMenu.ID, AdminTradeMenu.INFO, AdminTradeMenu.PRICE, AdminTradeMenu.USES,
                AdminTradeMenu.DIRECTION, AdminTradeMenu.REMOVE, AdminTradeMenu.BACK);
        assertDrawn(TalkMenu.ID, TalkMenu.SPEAKER, TalkMenu.BACK);
        assertDrawn(MailboxMenu.ID, MailboxMenu.BACK, MailboxMenu.COLLECT);
        assertDrawn(HistoryMenu.ID, HistoryMenu.BACK);
        assertDrawn(ReputationMenu.ID, ReputationMenu.PREVIOUS, ReputationMenu.BACK, ReputationMenu.NEXT);
        assertDrawn(BoardMenu.ID, BoardMenu.CONTRACTS, BoardMenu.BACK, BoardMenu.REROLL);
        assertDrawn(ContractsMenu.ID, ContractsMenu.BACK);
        assertDrawn(ContractMenu.ID, ContractMenu.INFO, ContractMenu.ACTION, ContractMenu.ABANDON, ContractMenu.BACK);
    }

    /** El marco de latón de cada placa, a media altura de su borde izquierdo. */
    private static void assertDrawn(String id, int... slots) throws IOException {
        BufferedImage image = ImageIO.read(MenuArtTest.class.getResource(BASE + "textures/menus/" + id + ".png"));
        for (int slot : slots) {
            assertEquals(0xFFDEAC4A, image.getRGB(7 + slot % 9 * 18, 17 + slot / 9 * 18 + 9), id + ", casilla " + slot);
        }
    }

    @Test
    void theButtonModelsAndThePackDescriptorAreInTheJar() {
        for (String model : List.of("invisible", TradersMenus.PREVIOUS, TradersMenus.NEXT, TradersMenus.BOARD,
                TradersMenus.ACCEPT, TradersMenus.DELIVER, TradersMenus.ABANDON, TradersMenus.TALK, TradersMenus.COUPON)) {
            assertNotNull(getClass().getResource(BASE + "items/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(BASE + "models/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(BASE + "textures/item/menus/" + model + ".png"), model);
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }

    /** El ítem arrow apunta en diagonal y es el mismo para los dos lados: con fondos, cada flecha lleva su modelo. */
    @Test
    void theArrowsUseTheirOwnModelOnlyWithDrawnMenus() {
        ItemStack item = mock(ItemStack.class);
        ItemMeta meta = mock(ItemMeta.class);
        when(item.getItemMeta()).thenReturn(meta);
        try {
            TradersMenus.register("", true);
            assertSame(item, TradersMenus.arrow(item, TradersMenus.NEXT));
            verify(meta, never()).setItemModel(any());

            TradersMenus.register("auto", true);
            TradersMenus.arrow(item, TradersMenus.NEXT);
            verify(meta).setItemModel(new NamespacedKey("rpgroll_traders", "menus/next"));
            verify(item).setItemMeta(meta);
        } finally {
            TradersMenus.register("", false);
        }
    }

    /** Sin el paquete el jugador vería «▯» y botones invisibles: auto se apaga solo. */
    @Test
    void autoUsesTheJarPackOnlyWhenItIsServed() {
        assertEquals("rpgroll_traders:menus", TradersMenus.pack("auto", true));
        assertEquals("", TradersMenus.pack("auto", false));
        assertEquals("", TradersMenus.pack("", true));
        assertEquals("", TradersMenus.pack(null, true));
        assertEquals("sackito:menus", TradersMenus.pack(" sackito:menus ", false));
    }
}
