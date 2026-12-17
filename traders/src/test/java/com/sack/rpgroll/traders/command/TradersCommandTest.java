package com.sack.rpgroll.traders.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.gui.TradersServices;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.stock.StockService;
import com.sack.rpgroll.traders.storage.JournalRow;
import com.sack.rpgroll.traders.storage.JournalState;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

class TradersCommandTest {

    final LangManager lang = mock(LangManager.class);
    final StockService stock = mock(StockService.class);
    final MemoryTradeStore store = new MemoryTradeStore();
    final TraderRegistry registry = new TraderRegistry(
            () -> List.of(Fixtures.trader("cave_goblin"), Fixtures.trader("blacksmith"), Fixtures.trader("farmer")),
            () -> List.of(Fixtures.trade("cave_goblin_iron"), Fixtures.trade("blacksmith_pickaxe"),
                    Fixtures.trade("farmer_wheat")), Logger.getAnonymousLogger());
    final TradersServices services = new TradersServices(registry, null, stock, null, null, null, null, null, lang,
            store, null, Runnable::run);
    final TradersCommand.Menus menus = mock(TradersCommand.Menus.class);
    final Player bob = mock(Player.class);
    final TradersCommand command = new TradersCommand(services, () -> { }, menus,
            name -> name.equals("Bob") ? bob : null, () -> List.of("Bob"));

    TradersCommandTest() {
        registry.reload();
    }

    void run(CommandSender sender, String... args) {
        command.onCommand(sender, mock(Command.class), "rpgtraders", args);
    }

    CommandSender admin() {
        ConsoleCommandSender console = mock(ConsoleCommandSender.class);
        when(console.hasPermission(anyString())).thenReturn(true);
        return console;
    }

    @Test
    void openUnknownTraderSaysSo() {
        CommandSender admin = admin();
        run(admin, "open", "nope", "Bob");
        verify(lang).send(admin, "general.unknown_trader", "trader", "nope");
        verify(menus, never()).shop(any(), any());
    }

    @Test
    void openFromConsoleNeedsPlayer() {
        CommandSender admin = admin();
        run(admin, "open", "cave_goblin");
        verify(lang).send(admin, "general.player_only");
        run(admin, "open", "cave_goblin", "Nadie");
        verify(lang).send(admin, "general.unknown_player", "player", "Nadie");
        verify(menus, never()).shop(any(), any());
        run(admin, "open", "cave_goblin", "Bob");
        verify(menus).shop(bob, registry.trader("cave_goblin").orElseThrow());
    }

    @Test
    void restockAllClearsUsage() {
        CommandSender admin = admin();
        run(admin, "restock", "all");
        verify(stock).restock("cave_goblin");
        verify(stock).restock("blacksmith");
        verify(stock).restock("farmer");
        verify(lang).send(admin, "admin.restocked_all");
    }

    @Test
    void restockOne() {
        CommandSender admin = admin();
        run(admin, "restock", "farmer");
        verify(stock).restock("farmer");
        verify(stock, never()).restock("cave_goblin");
    }

    @ParameterizedTest
    @ValueSource(strings = {"open", "restock", "audit", "reload"})
    void subcommandsNeedTheirPermission(String sub) {
        Player player = mock(Player.class);
        when(player.hasPermission("rpgtraders.use")).thenReturn(true);
        run(player, sub, "cave_goblin", "Bob");
        verify(lang).send(player, "general.no_permission");
        verify(menus, never()).shop(any(), any());
        verify(stock, never()).restock(anyString());
    }

    @Test
    void auditShowsTheRow() {
        UUID tx = UUID.randomUUID();
        store.saveJournal(new JournalRow(tx, UUID.randomUUID(), "cave_goblin", "cave_goblin_iron",
                JournalState.COMMITTED, new byte[0], new byte[0], null, 0, 1000, 2000));
        CommandSender admin = admin();
        run(admin, "audit", "tx", tx.toString());
        verify(lang).send(eq(admin), eq("admin.audit_line"), any(Object[].class));
        run(admin, "audit", "tx", "no-es-un-uuid");
        verify(lang).send(admin, "admin.audit_bad_id", "tx", "no-es-un-uuid");
        run(admin, "audit", "tx", UUID.randomUUID().toString());
        verify(lang).send(eq(admin), eq("admin.audit_not_found"), any(Object[].class));
    }

    @Test
    void auditSaysWhenTheDatabaseFails() {
        store.reads = java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("base caída"));
        CommandSender admin = admin();
        run(admin, "audit", "tx", UUID.randomUUID().toString());
        verify(lang).send(admin, "general.storage_error");
    }

    @Test
    void menuAndHistoryArePlayerOnly() {
        CommandSender admin = admin();
        run(admin, "menu");
        verify(lang).send(admin, "general.player_only");
        Player player = mock(Player.class);
        when(player.hasPermission(anyString())).thenReturn(true);
        run(player, "menu");
        verify(menus).hub(player);
        run(player, "history");
        verify(menus).history(player);
    }
}
