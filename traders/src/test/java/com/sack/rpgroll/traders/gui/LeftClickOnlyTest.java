package com.sack.rpgroll.traders.gui;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.Shop;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.trade.TradeTransactionService;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;

import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.traders.pricing.PricingService;
import com.sack.rpgroll.traders.pricing.QuoteBook;
import com.sack.rpgroll.traders.stock.StockService;

import java.time.Duration;
import java.util.UUID;

class LeftClickOnlyTest {

    @ParameterizedTest
    @EnumSource(value = ClickType.class, names = {"LEFT"}, mode = EnumSource.Mode.EXCLUDE)
    void onlyLeftClickConfirms(ClickType click) {
        TradeTransactionService transactions = mock(TradeTransactionService.class);
        LangManager lang = mock(LangManager.class);
        when(lang.component(any(), any())).thenReturn(Component.text("x"));
        when(lang.component(any())).thenReturn(Component.text("x"));
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        MutableClock clock = new MutableClock();
        TradersServices services = new TradersServices(null, null, null, mock(PricingService.class), null,
                new StockService(new MemoryTradeStore(), clock, Duration.ofSeconds(15), java.time.ZoneOffset.UTC),
                new QuoteBook(clock, Duration.ofSeconds(30)), transactions, null, null, null, null, lang, null, null, null, null,
                new Shop().reputation, null, null, null, null, null, Runnable::run);
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.createInventory(any(InventoryHolder.class), anyInt(), any(Component.class)))
                    .thenReturn(mock(Inventory.class));
            ConfirmMenu menu = new ConfirmMenu(player, services, new TraderVisit(Fixtures.trader("cave_goblin"), null),
                    Fixtures.trade("cave_goblin_iron"));
            menu.select(1);
            InventoryClickEvent event = mock(InventoryClickEvent.class);
            when(event.getClick()).thenReturn(click);
            when(event.getRawSlot()).thenReturn(ConfirmMenu.CONFIRM);
            menu.handleClick(event);
            verify(event).setCancelled(true);
            verify(transactions, never()).execute(any());
        }
    }
}
