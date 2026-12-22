package com.sack.rpgroll.traders.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traders.arbitrage.ArbitrageAudit;
import com.sack.rpgroll.traders.arbitrage.Cycle;
import com.sack.rpgroll.traders.arbitrage.Edge;
import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.contract.ContractService;
import com.sack.rpgroll.traders.fakes.Fixtures;
import com.sack.rpgroll.traders.fakes.MemoryTradeStore;
import com.sack.rpgroll.traders.fakes.MutableClock;
import com.sack.rpgroll.traders.gui.TradersServices;
import com.sack.rpgroll.traders.registry.ContentEditor;
import com.sack.rpgroll.traders.registry.ContractSettings;
import com.sack.rpgroll.traders.registry.ReputationSettings;
import com.sack.rpgroll.traders.registry.TraderRegistry;
import com.sack.rpgroll.traders.reputation.ReputationService;
import com.sack.rpgroll.traders.reputation.Target;
import com.sack.rpgroll.traders.spawn.TraderInstance;
import com.sack.rpgroll.traders.spawn.TraderSpawnService;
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

import java.time.ZoneOffset;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Logger;

class TradersCommandTest {

    final LangManager lang = mock(LangManager.class);
    final StockService stock = mock(StockService.class);
    final TraderSpawnService spawns = mock(TraderSpawnService.class);
    final ArbitrageAudit audit = mock(ArbitrageAudit.class);
    final ContractService contracts = mock(ContractService.class);
    final ContentEditor editor = mock(ContentEditor.class);
    final MemoryTradeStore store = new MemoryTradeStore();
    final TraderRegistry registry = new TraderRegistry(
            () -> List.of(Fixtures.trader("cave_goblin"), Fixtures.trader("blacksmith"), Fixtures.trader("farmer")),
            () -> List.of(Fixtures.trade("cave_goblin_iron"), Fixtures.trade("blacksmith_pickaxe"),
                    Fixtures.trade("farmer_wheat")), () -> List.of(Fixtures.faction("gremio_subterraneo")),
            Logger.getAnonymousLogger());
    final ReputationService reputation = new ReputationService(store, new MutableClock(), ZoneOffset.UTC,
            ReputationSettings::bundled, registry, change -> { });
    final TradersServices services = new TradersServices(registry, null, null, null, null, stock, null, null, null, null, null, null, lang,
            store, null, spawns, audit, reputation, contracts, null, null, editor, null, Runnable::run);
    final TradersCommand.Menus menus = mock(TradersCommand.Menus.class);
    final Player bob = mock(Player.class);
    final TradersCommand command = new TradersCommand(services, () -> { }, menus,
            name -> name.equals("Bob") ? bob : null,
            name -> name.equals("Ausente") ? new UUID(0, 9) : null, () -> List.of("Bob"),
            () -> List.of("world", "Aldea"));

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
    void boardOpensLikeATrader() {
        BoardDef campo = new BoardDef("campo", "Campo", 1, 0, 0, List.of());
        when(contracts.settings()).thenReturn(new ContractSettings(3, 0.5, 0, null, 2, Map.of(), List.of(),
                Map.of("campo", campo), true));
        CommandSender admin = admin();
        run(admin, "board", "nope", "Bob");
        verify(lang).send(admin, "general.unknown_board", "board", "nope");
        run(admin, "board", "campo");
        verify(lang).send(admin, "general.player_only");
        run(admin, "board", "campo", "Nadie");
        verify(lang).send(admin, "general.unknown_player", "player", "Nadie");
        run(admin, "board");
        verify(lang).send(admin, "usage.admin");
        verify(menus, never()).board(any(), any());
        run(admin, "board", "Campo", "Bob");
        verify(menus).board(bob, campo);
        assertEquals(List.of("campo"), complete(admin, "board", "ca"));
        assertEquals(List.of("Bob"), complete(admin, "board", "campo", "b"));
        assertEquals(List.of(), complete(mock(Player.class), "board", "ca"));
    }

    @Test
    void theEditorCommands() {
        when(bob.hasPermission("rpgtraders.admin.edit")).thenReturn(true);
        run(bob, "admin");
        verify(menus).admin(bob);
        run(bob, "edit", "Farmer");
        verify(menus).edit(bob, "farmer");
        run(bob, "edit", "nope");
        verify(lang).send(bob, "general.unknown_trader", "trader", "nope");

        when(editor.createTrader("nuevo")).thenReturn(Optional.empty());
        when(editor.createTrader("farmer")).thenReturn(Optional.of("repetido"));
        run(bob, "create", "Nuevo");
        verify(menus).edit(bob, "nuevo");
        run(bob, "create", "farmer");
        verify(lang).send(bob, "editor.failed", "error", "repetido");
        CommandSender console = admin();
        run(console, "create", "nuevo");
        verify(lang).send(console, "editor.created", "id", "nuevo");
        run(console, "edit", "farmer");
        verify(lang).send(console, "general.player_only");

        when(editor.enable("farmer", false)).thenReturn(Optional.empty());
        run(console, "remove", "farmer");
        verify(editor).enable("farmer", false);
        run(console, "remove");
        verify(lang).send(console, "usage.admin");
        assertEquals(List.of("farmer"), complete(bob, "edit", "fa"));
        assertEquals(List.of("farmer"), complete(bob, "remove", "fa"));

        Player eve = mock(Player.class);
        for (String sub : List.of("admin", "edit", "create", "remove")) {
            run(eve, sub, "farmer");
        }
        verify(lang, times(4)).send(eve, "general.no_permission");
        verify(editor, times(1)).enable(anyString(), org.mockito.ArgumentMatchers.anyBoolean());
        assertEquals(List.of(), complete(eve, "remove", "fa"));
    }

    @Test
    void contractsIsForPlayers() {
        Player player = mock(Player.class);
        run(player, "contracts");
        verify(menus).contracts(player);
        assertEquals(List.of("contracts"), complete(player, "con"));
    }

    @Test
    void restockAllClearsUsage() {
        CommandSender admin = admin();
        run(admin, "restock", "all");
        verify(stock).restock("cave_goblin", List.of(Fixtures.trade("cave_goblin_iron")));
        verify(stock).restock(eq("blacksmith"), any());
        verify(stock).restock(eq("farmer"), any());
        verify(lang).send(admin, "admin.restocked_all");
    }

    @Test
    void restockOne() {
        CommandSender admin = admin();
        run(admin, "restock", "farmer");
        verify(stock).restock(eq("farmer"), any());
        verify(stock, never()).restock(eq("cave_goblin"), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"open", "board", "spawn", "despawn", "restock", "audit", "setreputation", "event", "reload"})
    void subcommandsNeedTheirPermission(String sub) {
        Player player = mock(Player.class);
        when(player.hasPermission("rpgtraders.use")).thenReturn(true);
        run(player, sub, "cave_goblin", "Bob");
        verify(lang).send(player, "general.no_permission");
        verify(menus, never()).shop(any(), any());
        verify(stock, never()).restock(anyString(), any());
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
    void auditArbitrageShowsTheSteps() {
        Edge edge = new Edge("a/x", "a/x", 4, Map.of("minecraft:bread", 1.0), "minecraft:bread", 2);
        Cycle cycle = new Cycle("minecraft:bread", 2, List.of(new Cycle.Step(edge, 1)));
        List<Cycle> found = new ArrayList<>();
        doAnswer(i -> {
            i.<Consumer<List<Cycle>>>getArgument(0).accept(found);
            return null;
        }).when(audit).run(any());
        CommandSender admin = admin();
        run(admin, "audit", "arbitrage");
        verify(lang).send(admin, "admin.arbitrage_none");
        found.addAll(Collections.nCopies(12, cycle));
        when(audit.disabled()).thenReturn(Set.of("b/y", "a/x"));
        run(admin, "audit", "arbitrage");
        verify(lang, times(10)).send(admin, "admin.arbitrage_cycle", "gain", "100");
        verify(lang, times(10)).send(admin, "admin.arbitrage_step", "step", "a/x: 1 bread → 2 bread");
        verify(lang, times(10)).send(admin, "admin.arbitrage_laps", "laps", 4);
        verify(lang).send(admin, "admin.arbitrage_more", "count", 2);
        verify(lang).send(admin, "admin.arbitrage_disabled", "trades", "a/x, b/y");
        assertEquals(List.of("arbitrage"), command.onTabComplete(admin, mock(Command.class), "rpgtraders",
                new String[]{"audit", "ar"}));
    }

    /** También la de alguien que no está conectado. */
    @Test
    void auditPlayerOpensTheirHistory() {
        when(bob.hasPermission("rpgtraders.admin.audit")).thenReturn(true);
        when(bob.getUniqueId()).thenReturn(new UUID(0, 1));
        run(bob, "audit", "player", "Bob");
        verify(menus).history(bob, new UUID(0, 1));
        run(bob, "audit", "player", "Ausente");
        verify(menus).history(bob, new UUID(0, 9));
        run(bob, "audit", "player", "Nadie");
        verify(lang).send(bob, "general.unknown_player", "player", "Nadie");
        CommandSender console = admin();
        run(console, "audit", "player", "Bob");
        verify(lang).send(console, "general.player_only");
        assertEquals(List.of("player"), complete(bob, "audit", "pl"));
        assertEquals(List.of("Bob"), complete(bob, "audit", "player", "b"));
    }

    @Test
    void auditSaysWhenTheDatabaseFails() {
        store.reads = java.util.concurrent.CompletableFuture.failedFuture(new IllegalStateException("base caída"));
        CommandSender admin = admin();
        run(admin, "audit", "tx", UUID.randomUUID().toString());
        verify(lang).send(admin, "general.storage_error");
    }

    final TraderInstance placed = new TraderInstance(UUID.randomUUID(), "farmer", "world", 0, 64, 0, 0, 0, 0);

    Player adminPlayer() {
        Player player = mock(Player.class);
        when(player.hasPermission(anyString())).thenReturn(true);
        return player;
    }

    @Test
    void spawnNeedsAPlayerAndAKnownTrader() {
        CommandSender admin = admin();
        run(admin, "spawn", "farmer");
        verify(lang).send(admin, "general.player_only");
        run(admin, "spawn", "nope");
        verify(lang).send(admin, "general.unknown_trader", "trader", "nope");
        verify(spawns, never()).place(any(), any());
    }

    @Test
    void spawnPermanentTemporaryOrFails() {
        var farmer = registry.trader("farmer").orElseThrow();
        Player player = adminPlayer();
        when(spawns.place(any(), any())).thenReturn(Optional.of(placed));
        when(spawns.summon(any(), any())).thenReturn(Optional.of(placed));
        run(player, "spawn", "farmer");
        verify(lang).send(player, "admin.spawned", "trader", farmer.displayName());
        run(player, "spawn", "farmer", "temp");
        verify(lang).send(player, "admin.spawned_temp", "trader", farmer.displayName());
        when(spawns.place(any(), any())).thenReturn(Optional.empty());
        run(player, "spawn", "farmer");
        verify(lang).send(player, "admin.spawn_failed", "trader", farmer.displayName());
    }

    @Test
    void despawnSaysWhichOrThatThereIsNone() {
        Player player = adminPlayer();
        when(spawns.nearest(any(), org.mockito.ArgumentMatchers.anyDouble())).thenReturn(Optional.empty());
        run(player, "despawn");
        verify(lang).send(player, "admin.despawn_none");
        when(spawns.nearest(any(), org.mockito.ArgumentMatchers.anyDouble())).thenReturn(Optional.of(placed));
        run(player, "despawn");
        verify(spawns).despawn(placed.id());
        verify(lang).send(player, "admin.despawned", "trader",
                registry.trader("farmer").orElseThrow().displayName());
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
        run(player, "reputation");
        verify(menus).reputation(player);
        run(player, "catalog");
        verify(menus).catalog(player);
    }

    static final UUID BOB = new UUID(0, 7);

    @Test
    void setReputationOfATraderOrAFaction() {
        when(bob.getUniqueId()).thenReturn(BOB);
        when(bob.getName()).thenReturn("Bob");
        CommandSender admin = admin();
        run(admin, "setreputation", "Bob", "cave_goblin", "600");
        assertEquals(600, reputation.points(BOB, Target.trader("cave_goblin")));
        verify(lang).send(admin, "admin.reputation_set", "player", "Bob", "target",
                registry.trader("cave_goblin").orElseThrow().displayName(), "points", "600", "level", "&bRespetado");
        run(admin, "setreputation", "Bob", "Gremio_Subterraneo", "-200");
        assertEquals(-200, reputation.points(BOB, Target.faction("gremio_subterraneo")));
    }

    @Test
    void setReputationRejectsWhatItCannotDo() {
        when(bob.getUniqueId()).thenReturn(BOB);
        CommandSender admin = admin();
        run(admin, "setreputation", "Bob", "cave_goblin");
        verify(lang).send(admin, "usage.admin");
        run(admin, "setreputation", "Nadie", "cave_goblin", "1");
        verify(lang).send(admin, "general.unknown_player", "player", "Nadie");
        run(admin, "setreputation", "Bob", "fantasma", "1");
        verify(lang).send(admin, "admin.unknown_target", "target", "fantasma");
        for (String value : List.of("mucho", "NaN", "10001", "-501")) {
            run(admin, "setreputation", "Bob", "cave_goblin", value);
            verify(lang).send(admin, "admin.bad_points", "value", value, "min", "-500", "max", "10000");
        }
        assertTrue(store.reputation.isEmpty());
    }

    @Test
    void setReputationCompletesItsThreeArguments() {
        CommandSender admin = admin();
        assertEquals(List.of("Bob"), complete(admin, "setreputation", "b"));
        assertEquals(List.of("cave_goblin"), complete(admin, "setreputation", "Bob", "cave"));
        assertEquals(List.of("gremio_subterraneo"), complete(admin, "setreputation", "Bob", "grem"));
        assertEquals(List.of("50"), complete(admin, "setreputation", "Bob", "cave_goblin", "5"));
        assertEquals(List.of(), complete(mock(Player.class), "setreputation", "b"));
    }

    List<String> complete(CommandSender sender, String... args) {
        return command.onTabComplete(sender, mock(Command.class), "rpgtraders", args);
    }

    @Test
    void anEventNeedsAWorldAndAGoodDuration() {
        CommandSender admin = admin();
        run(admin, "event", "world");
        verify(lang).send(admin, "usage.admin");
        run(admin, "event", "nope", "feria", "20m");
        verify(lang).send(admin, "event.unknown_world", "world", "nope");
        run(admin, "event", "world", "feria", "mucho");
        verify(lang).send(eq(admin), eq("event.bad_duration"), eq("error"), anyString());
        verify(spawns, never()).event(any(), any(), any());
    }

    @Test
    void anEventStartsAndStops() {
        CommandSender admin = admin();
        when(spawns.event("Aldea", "feria", Duration.ofMinutes(20))).thenReturn(2);
        run(admin, "event", "aldea", "Feria", "20m");
        verify(lang).send(admin, "event.started", "event", "feria", "world", "Aldea", "time", "20 min", "traders", 2);
        when(spawns.defaultLifetime()).thenReturn(Duration.ofMinutes(15));
        run(admin, "event", "world", "feria");
        verify(spawns).event("world", "feria", Duration.ofMinutes(15));
        run(admin, "event", "world", "feria", "stop");
        verify(lang).send(admin, "event.not_running", "event", "feria", "world", "world");
        when(spawns.endEvent("world", "feria")).thenReturn(true);
        run(admin, "event", "world", "feria", "stop");
        verify(lang).send(admin, "event.stopped", "event", "feria", "world", "world");
        assertEquals(List.of("world"), complete(admin, "event", "w"));
        assertEquals(List.of("stop"), complete(admin, "event", "world", "feria", "s"));
    }

    /** Recorre la lista de verdad: una orden nueva entra sola en esta prueba. */
    @Test
    void everyAdminCommandNeedsItsPermission() {
        Player eve = mock(Player.class);
        when(bob.getUniqueId()).thenReturn(new UUID(0, 1));
        for (String sub : TradersCommand.ADMIN) {
            for (String[] args : new String[][]{{sub}, {sub, "farmer"}, {sub, "farmer", "Bob"}, {sub, "all"}, {sub, "Bob", "farmer", "5"},
                    {sub, "world", "feria", "20m"}, {sub.toUpperCase(java.util.Locale.ROOT), "farmer"}}) {
                run(eve, args);
                verify(lang).send(eve, "general.no_permission");
                org.mockito.Mockito.clearInvocations(lang);
                for (int i = 2; i <= args.length + 1; i++) {
                    String[] typed = java.util.Arrays.copyOf(args, i);
                    typed[i - 1] = "";
                    assertEquals(List.of(), complete(eve, typed), String.join(" ", typed));
                }
            }
            assertEquals(List.of(), complete(eve, sub).stream().filter(TradersCommand.ADMIN::contains).toList());
        }
        org.mockito.Mockito.verifyNoInteractions(menus, stock, spawns, audit, editor);
        assertEquals(0, reputation.points(new UUID(0, 1), com.sack.rpgroll.traders.reputation.Target.trader("farmer")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"NaN", "Infinity", "-Infinity", "1e308", "-1e308", "-501", "", "0x10"})
    void reputationOutOfRangeIsRejected(String points) {
        when(bob.getUniqueId()).thenReturn(new UUID(0, 1));
        run(admin(), "setreputation", "Bob", "farmer", points);
        verify(lang).send(any(), eq("admin.bad_points"), any(Object[].class));
        assertEquals(0, reputation.points(new UUID(0, 1), com.sack.rpgroll.traders.reputation.Target.trader("farmer")));
    }
}
