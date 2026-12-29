package com.sack.rpgroll.utilities.command;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.device.DeviceService;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import com.sack.rpgroll.utilities.scheduler.UtilitiesScheduler;
import com.sack.rpgroll.utilities.storage.Database;
import org.bukkit.command.CommandSender;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

class RpguCommandTest {
    @TempDir Path dir;

    LangManager lang = mock(LangManager.class);
    DeviceRepository repo = mock(DeviceRepository.class);
    DeviceService devices = mock(DeviceService.class);
    AuditLog audit = mock(AuditLog.class);
    UtilitiesItems items = mock(UtilitiesItems.class);
    UtilitiesRegistry registry = mock(UtilitiesRegistry.class);
    ChunkIndex index = new ChunkIndex();
    Database db = mock(Database.class);
    RpguCommand cmd;
    RpguAdminCommands admin;
    RpguAdminCommands.Host host = mock(RpguAdminCommands.Host.class);
    /** El texto de cada {@code /rpgu recipes} que abrió el visor. */
    List<String> recipesOpened = new java.util.ArrayList<>();

    UUID id = UUID.randomUUID();
    UUID owner = UUID.randomUUID();
    DeviceType type = mock(DeviceType.class);

    @BeforeEach void setUp() {
        when(type.id()).thenReturn("debug_buffer");
        when(registry.get("debug_buffer")).thenReturn(Optional.of(type));
        when(db.dialect()).thenReturn(com.sack.rpgroll.utilities.storage.Dialect.SQLITE);
        when(db.sqliteFile()).thenReturn(dir.resolve("data.db").toAbsolutePath().normalize());
        admin = new RpguAdminCommands(lang, dir, db, repo, index, devices, audit, items,
                registry, mock(UtilitiesScheduler.class), Runnable::run, host);
        cmd = new RpguCommand(lang, repo, mock(TrustRepository.class), Runnable::run, p -> { },
                (p, text) -> recipesOpened.add(text), admin);
    }

    CommandSender sender(boolean admin) {
        Player p = mock(Player.class);
        when(p.getName()).thenReturn("Sack");
        when(p.getInventory()).thenReturn(mock(PlayerInventory.class));
        when(p.hasPermission(anyString())).thenAnswer(i -> admin || !i.getArgument(0, String.class).contains("admin"));
        return p;
    }

    DeviceRow row(BlockPos pos, boolean broken) {
        return new DeviceRow(id, "debug_buffer", pos, owner, "TRUSTED", DeviceState.OFF, "{}", broken, Map.of());
    }

    @Test void givingABatteryMakesDistinctItemsAndAuditsItAsAnItem() {
        List<ItemStack> made = new java.util.ArrayList<>();
        admin.extraItem("battery_portable", () -> {
            ItemStack s = mock(ItemStack.class);
            made.add(s);
            return s;
        });
        Player target = mock(Player.class);
        PlayerInventory inv = mock(PlayerInventory.class);
        when(target.getName()).thenReturn("Ana");
        when(target.getInventory()).thenReturn(inv);
        try (var bukkit = mockStatic(org.bukkit.Bukkit.class)) {
            bukkit.when(() -> org.bukkit.Bukkit.getPlayerExact("Ana")).thenReturn(target);
            cmd.onCommand(sender(true), null, "rpgu", new String[]{"give", "Ana", "battery_portable", "3"});
        }
        assertEquals(3, new java.util.HashSet<>(made).size()); // tres baterías, cada una con su reserva
        for (ItemStack s : made) verify(inv).addItem(s);
        verify(audit).record("Sack", "item.admin.give", "battery_portable", "Ana x3");
    }

    @Test void trustFindsAPlayerOutOfTheNameCache() {
        TrustRepository trust = mock(TrustRepository.class);
        when(trust.trust(any(), any())).thenReturn(CompletableFuture.completedFuture(null));
        cmd = new RpguCommand(lang, repo, trust, Runnable::run, p -> { }, (p, text) -> { }, admin);
        Player me = (Player) sender(false);
        when(me.getUniqueId()).thenReturn(owner);
        OfflinePlayer ana = mock(OfflinePlayer.class);
        UUID anaId = UUID.randomUUID();
        when(ana.getName()).thenReturn("Ana");
        when(ana.getUniqueId()).thenReturn(anaId);
        try (var bukkit = mockStatic(org.bukkit.Bukkit.class)) {
            bukkit.when(org.bukkit.Bukkit::getOfflinePlayers).thenReturn(new OfflinePlayer[] {ana});
            cmd.onCommand(me, mock(org.bukkit.command.Command.class), "rpgu", new String[] {"trust", "Ana"});
        }
        verify(trust).trust(owner, anaId);
    }

    @Test void adminSubcommandsAreHiddenWithoutPermission() {
        List<String> player = cmd.onTabComplete(sender(false), null, "rpgu", new String[]{""});
        List<String> admin = cmd.onTabComplete(sender(true), null, "rpgu", new String[]{""});

        assertFalse(player.contains("restore"));
        assertFalse(player.contains("backup"));
        assertTrue(player.contains("trust"));
        assertTrue(admin.contains("restore"));
    }

    @Test void restoreWithoutConfirmDoesNothing() throws Exception {
        Files.createDirectories(dir.resolve("backups"));
        Files.writeString(dir.resolve("backups/c1.db"), "x");

        cmd.onCommand(sender(true), null, "rpgu", new String[]{"restore", "c1"});

        assertFalse(Files.exists(dir.resolve("restore.pending")));
        cmd.onCommand(sender(true), null, "rpgu", new String[]{"restore", "c1", "confirm"});
        assertEquals("c1", Files.readString(dir.resolve("restore.pending")));
    }

    @Test void restoreIsRefusedWithoutAdminPermission() throws Exception {
        Files.createDirectories(dir.resolve("backups"));
        Files.writeString(dir.resolve("backups/c1.db"), "x");

        cmd.onCommand(sender(false), null, "rpgu", new String[]{"restore", "c1", "confirm"});

        assertFalse(Files.exists(dir.resolve("restore.pending")));
    }

    @Test void removeWithoutConfirmDoesNothing() {
        cmd.onCommand(sender(true), null, "rpgu", new String[]{"machine", "remove", id.toString()});

        verify(repo, never()).delete(any());
        verify(devices, never()).remove(any(), any(), any(), any());
    }

    @Test void removeWithConfirmDeletesRowAndClearsTheWorld() {
        BlockPos pos = new BlockPos("w", 1, 2, 3);
        when(repo.loadById(id)).thenReturn(CompletableFuture.completedFuture(Optional.of(row(pos, false))));
        when(devices.remove(id, pos, owner, type)).thenReturn(CompletableFuture.completedFuture(null));

        cmd.onCommand(sender(true), null, "rpgu", new String[]{"machine", "remove", id.toString(), "confirm"});

        InOrder o = inOrder(devices, audit);
        o.verify(devices).remove(id, pos, owner, type); // evict + delete + unsaved, el mismo camino que el menú
        o.verify(audit).record(eq("Sack"), eq("device.admin.remove"), eq(id.toString()), contains("debug_buffer"));
    }

    @Test void recoverItemFormGivesABoundItem() {
        when(repo.loadById(id)).thenReturn(CompletableFuture.completedFuture(Optional.of(row(null, false))));
        ItemStack bound = mock(ItemStack.class);
        when(items.createBound(type, id)).thenReturn(bound);
        CommandSender s = sender(true);

        cmd.onCommand(s, null, "rpgu", new String[]{"machine", "recover", id.toString()});

        verify(((Player) s).getInventory()).addItem(bound);
        verify(repo, never()).recoverToItemForm(any());
        verify(audit).record(eq("Sack"), eq("device.admin.recover"), eq(id.toString()), anyString());
    }

    @Test void recoverBrokenMovesRowToItemFormBeforeGivingTheItem() {
        BlockPos pos = new BlockPos("w", 1, 2, 3);
        DeviceRow broken = row(pos, true);
        when(repo.loadById(id)).thenReturn(CompletableFuture.completedFuture(Optional.of(broken)));
        when(repo.recoverToItemForm(broken)).thenReturn(CompletableFuture.failedFuture(new RuntimeException("boom")));
        CommandSender s = sender(true);

        cmd.onCommand(s, null, "rpgu", new String[]{"machine", "recover", id.toString()});

        // Si la fila no pasó a forma de ítem, no se da nada ni se toca el mundo: nada que duplicar.
        verify(items, never()).createBound(any(), any());
        verify(((Player) s).getInventory(), never()).addItem(any(ItemStack[].class));
        verify(devices, never()).evict(any(), any(), any(), any());

        ItemStack bound = mock(ItemStack.class);
        when(items.createBound(type, id)).thenReturn(bound);
        when(repo.recoverToItemForm(broken)).thenReturn(CompletableFuture.completedFuture(true));
        cmd.onCommand(s, null, "rpgu", new String[]{"machine", "recover", id.toString()});

        InOrder o = inOrder(repo, devices, ((Player) s).getInventory());
        o.verify(repo).recoverToItemForm(broken);
        o.verify(devices).evict(id, pos, owner, type);
        o.verify(((Player) s).getInventory()).addItem(bound);
    }

    @Test void restoreIsRefusedForMysqlOrAnotherFile() throws Exception {
        Files.createDirectories(dir.resolve("backups"));
        Files.writeString(dir.resolve("backups/c1.db"), "x");
        when(db.sqliteFile()).thenReturn(dir.resolve("otra.db").toAbsolutePath().normalize());

        cmd.onCommand(sender(true), null, "rpgu", new String[]{"restore", "c1", "confirm"});
        when(db.sqliteFile()).thenReturn(null);
        when(db.dialect()).thenReturn(com.sack.rpgroll.utilities.storage.Dialect.MYSQL);
        cmd.onCommand(sender(true), null, "rpgu", new String[]{"restore", "c1", "confirm"});

        assertFalse(Files.exists(dir.resolve("restore.pending")));
        verify(lang, times(2)).send(any(), eq("rpgu.restore.unsupported"));
    }

    @Test void recoverAPlacedRowOnlyWhenItsPositionIsStale() {
        BlockPos pos = new BlockPos("w", 1, 2, 3);
        DeviceRow placed = row(pos, false);
        when(repo.loadById(id)).thenReturn(CompletableFuture.completedFuture(Optional.of(placed)));
        when(devices.isStale(id, pos, type)).thenReturn(CompletableFuture.completedFuture(false));
        CommandSender s = sender(true);

        cmd.onCommand(s, null, "rpgu", new String[]{"machine", "recover", id.toString()});
        verify(repo, never()).recoverToItemForm(any()); // el portador está: no hay nada que recuperar

        ItemStack bound = mock(ItemStack.class);
        when(items.createBound(type, id)).thenReturn(bound);
        when(devices.isStale(id, pos, type)).thenReturn(CompletableFuture.completedFuture(true));
        when(repo.recoverToItemForm(placed)).thenReturn(CompletableFuture.completedFuture(true));
        cmd.onCommand(s, null, "rpgu", new String[]{"machine", "recover", id.toString()});

        InOrder o = inOrder(repo, devices, ((Player) s).getInventory());
        o.verify(repo).recoverToItemForm(placed);
        o.verify(devices).evict(id, pos, owner, type);
        o.verify(((Player) s).getInventory()).addItem(bound);
    }

    // --- energía ---

    record Kind(com.sack.rpgroll.utilities.api.EnergySpec spec) implements DeviceType {
        @Override public String id() { return "test"; }
        @Override public int tier() { return 1; }
        @Override public org.bukkit.Material carrier() { return null; }
        @Override public com.sack.rpgroll.utilities.api.EnergySpec energy() { return spec; }
    }

    final com.sack.rpgroll.utilities.energy.EnergyService energy =
            new com.sack.rpgroll.utilities.energy.EnergyService(com.sack.rpgroll.utilities.energy.EnergyConfig.DEFAULTS);

    com.sack.rpgroll.utilities.device.Device energyDevice(com.sack.rpgroll.utilities.api.EnergyRole role, int x, long stored) {
        long cap = role == com.sack.rpgroll.utilities.api.EnergyRole.CABLE ? 0 : 1000;
        var d = new com.sack.rpgroll.utilities.device.Device(UUID.randomUUID(),
                new Kind(new com.sack.rpgroll.utilities.api.EnergySpec(cap, 100, 100, role, 0)),
                new BlockPos("w", x, 0, 0), owner, "PRIVATE", DeviceState.OFF, new java.util.HashMap<>(),
                new com.sack.rpgroll.utilities.device.DeviceInventory(0, null));
        if (stored > 0) d.data.put("energy", Long.toString(stored));
        index.put(d);
        energy.onActivate(d);
        return d;
    }

    /** Un jugador admin mirando al bloque de {@code at}. */
    Player looking(boolean admin, BlockPos at) {
        Player p = (Player) sender(admin);
        org.bukkit.block.Block b = mock(org.bukkit.block.Block.class);
        org.bukkit.World w = mock(org.bukkit.World.class);
        when(w.getName()).thenReturn(at.world());
        when(b.getWorld()).thenReturn(w);
        when(b.getX()).thenReturn(at.x());
        when(b.getY()).thenReturn(at.y());
        when(b.getZ()).thenReturn(at.z());
        when(p.getTargetBlockExact(5)).thenReturn(b);
        return p;
    }

    @Test void setAndAddSaturate() {
        admin.energy(energy);
        var d = energyDevice(com.sack.rpgroll.utilities.api.EnergyRole.STORAGE, 0, 0);
        Player p = looking(true, d.pos);
        String[] set = {"admin", "energy", "set", "500"};

        cmd.onCommand(p, null, "rpgu", set);
        assertEquals(500, com.sack.rpgroll.utilities.api.EnergySpec.stored(d));
        verify(audit).record("Sack", "energy.admin.set", d.id.toString(), "0 \u2192 500");

        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "set", Long.toString(Long.MAX_VALUE)});
        assertEquals(1000, com.sack.rpgroll.utilities.api.EnergySpec.stored(d)); // recortado a la capacidad

        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "add", Long.toString(Long.MIN_VALUE)});
        assertEquals(0, com.sack.rpgroll.utilities.api.EnergySpec.stored(d)); // 1000 + MIN satura y recorta a 0
        verify(audit).record("Sack", "energy.admin.add", d.id.toString(), "1000 \u2192 0");

        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "add", Long.toString(Long.MAX_VALUE)});
        assertEquals(1000, com.sack.rpgroll.utilities.api.EnergySpec.stored(d));
        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "add", "-300"});
        assertEquals(700, com.sack.rpgroll.utilities.api.EnergySpec.stored(d));

        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "set", "-5"}); // set no admite negativos
        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "set", "x"});
        assertEquals(700, com.sack.rpgroll.utilities.api.EnergySpec.stored(d));
        verify(lang, times(2)).send(p, "energy.admin.usage");
    }

    @Test void energySetNeedsAnEnergyDeviceInSight() {
        admin.energy(energy);
        var cable = energyDevice(com.sack.rpgroll.utilities.api.EnergyRole.CABLE, 0, 0);
        Player p = looking(true, cable.pos);
        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "set", "5"});
        Player nowhere = looking(true, new BlockPos("w", 50, 0, 0));
        cmd.onCommand(nowhere, null, "rpgu", new String[]{"admin", "energy", "set", "5"});

        verify(lang).send(p, "energy.admin.none");
        verify(lang).send(nowhere, "energy.admin.none");
        verify(audit, never()).record(any(), any(), any(), any());
    }

    @Test void commandsRequireAdmin() {
        admin.energy(energy);
        var d = energyDevice(com.sack.rpgroll.utilities.api.EnergyRole.STORAGE, 0, 10);
        var cable = energyDevice(com.sack.rpgroll.utilities.api.EnergyRole.CABLE, 1, 0);
        Player p = looking(false, d.pos);
        Player c = looking(false, cable.pos);

        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "set", "500"});
        cmd.onCommand(c, null, "rpgu", new String[]{"admin", "network", "inspect"});

        assertEquals(10, com.sack.rpgroll.utilities.api.EnergySpec.stored(d));
        verify(lang).send(p, "rpgu.no_permission");
        verify(lang).send(c, "rpgu.no_permission");
        verify(audit, never()).record(any(), any(), any(), any());
        verify(lang, never()).send(eq(c), eq("energy.admin.network.head"), any(Object[].class));
    }

    @Test void networkInspectShowsTotalsAndTheFiveFullestNodes() {
        admin.energy(energy);
        var cable = energyDevice(com.sack.rpgroll.utilities.api.EnergyRole.CABLE, 0, 0);
        int[][] around = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        for (int i = 0; i < 6; i++) {
            var d = new com.sack.rpgroll.utilities.device.Device(UUID.randomUUID(),
                    new Kind(new com.sack.rpgroll.utilities.api.EnergySpec(1000, 100, 100,
                            com.sack.rpgroll.utilities.api.EnergyRole.STORAGE, 0)),
                    new BlockPos("w", around[i][0], around[i][1], around[i][2]), owner, "PRIVATE", DeviceState.OFF,
                    new java.util.HashMap<>(), new com.sack.rpgroll.utilities.device.DeviceInventory(0, null));
            d.data.put("energy", Integer.toString((i + 1) * 100));
            index.put(d);
            energy.onActivate(d);
        }
        Player p = looking(true, cable.pos);

        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "network", "inspect"});

        verify(lang).send(eq(p), eq("energy.admin.network.head"), any(Object[].class));
        verify(lang, times(5)).send(eq(p), eq("energy.admin.network.node"), any(Object[].class));
        verify(lang).send(eq(p), eq("energy.admin.network.node"), eq("pos"), any(), eq("type"), any(), eq("stored"), eq("600"));
        verify(lang, never()).send(eq(p), eq("energy.admin.network.node"), eq("pos"), any(), eq("type"), any(),
                eq("stored"), eq("100")); // el sexto, el más vacío, queda fuera
    }

    @Test void badAmountsGiveUsageAndChangeNothing() {
        admin.energy(energy);
        var d = energyDevice(com.sack.rpgroll.utilities.api.EnergyRole.STORAGE, 0, 10);
        Player p = looking(true, d.pos);

        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "set", "9999999999999999999"}); // desborda long
        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "add", "9999999999999999999"});
        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "set"});
        cmd.onCommand(p, null, "rpgu", new String[]{"admin", "energy", "add"});

        assertEquals(10, com.sack.rpgroll.utilities.api.EnergySpec.stored(d));
        verify(lang, times(4)).send(p, "energy.admin.usage");
        verify(audit, never()).record(any(), any(), any(), any());
    }

    @Test void adminTabCompletesEnergyAndNetworkOnlyForAdmins() {
        assertEquals(List.of("energy"), cmd.onTabComplete(sender(true), null, "rpgu", new String[]{"admin", "e"}));
        assertEquals(List.of("set", "add"), cmd.onTabComplete(sender(true), null, "rpgu", new String[]{"admin", "energy", ""}));
        assertEquals(List.of("inspect"), cmd.onTabComplete(sender(true), null, "rpgu", new String[]{"admin", "network", ""}));
        assertTrue(cmd.onTabComplete(sender(false), null, "rpgu", new String[]{"admin", ""}).isEmpty());
    }

    // --- recetas ---

    @Test void recipesOpensTheViewerWithAndWithoutText() {
        CommandSender s = sender(false);

        cmd.onCommand(s, null, "rpgu", new String[]{"recipes"});
        cmd.onCommand(s, null, "rpgu", new String[]{"recipes", "dust", "iron"});

        assertEquals(List.of("", "dust iron"), recipesOpened);
    }

    @Test void recipesFromTheConsoleIsPlayersOnly() {
        CommandSender console = mock(org.bukkit.command.ConsoleCommandSender.class);

        cmd.onCommand(console, null, "rpgu", new String[]{"recipes", "iron"});

        assertEquals(List.of(), recipesOpened);
        verify(lang).send(console, "rpgu.player_only");
    }

    @Test void recipesIsOfferedToEveryoneAndRecipeOnlyToAdmins() {
        List<String> player = cmd.onTabComplete(sender(false), null, "rpgu", new String[]{"rec"});
        List<String> admin = cmd.onTabComplete(sender(true), null, "rpgu", new String[]{"rec"});

        assertEquals(List.of("recipes"), player);
        assertEquals(List.of("recipes", "recipe"), admin);
        assertEquals(List.of("validate"), cmd.onTabComplete(sender(true), null, "rpgu", new String[]{"recipe", ""}));
        assertEquals(List.of(), cmd.onTabComplete(sender(false), null, "rpgu", new String[]{"recipe", ""}));
    }

    @Test void recipeValidateSaysAllGoodWhenThereAreNoProblems() {
        when(host.validateRecipes()).thenReturn(List.of());
        CommandSender s = sender(true);

        cmd.onCommand(s, null, "rpgu", new String[]{"recipe", "validate"});

        verify(lang).send(s, "rpgu.validate.ok", "types", 0);
        verify(lang, never()).send(eq(s), eq("rpgu.validate.problem"), any(Object[].class));
        verify(host, never()).validate(); // solo las recetas
    }

    @Test void recipeValidateListsEveryProblem() {
        when(host.validateRecipes()).thenReturn(List.of("primero", "segundo"));
        CommandSender s = sender(true);

        cmd.onCommand(s, null, "rpgu", new String[]{"recipe", "validate"});

        verify(lang).send(s, "rpgu.validate.problem", "problem", "primero");
        verify(lang).send(s, "rpgu.validate.problem", "problem", "segundo");
        verify(lang, never()).send(eq(s), eq("rpgu.validate.ok"), any(Object[].class));
    }

    @Test void recipeValidateNeedsAdminAndAnotherWordGivesUsage() {
        CommandSender player = sender(false);
        CommandSender admin = sender(true);

        cmd.onCommand(player, null, "rpgu", new String[]{"recipe", "validate"});
        cmd.onCommand(admin, null, "rpgu", new String[]{"recipe"});
        cmd.onCommand(admin, null, "rpgu", new String[]{"recipe", "otra"});

        verify(lang).send(player, "rpgu.no_permission");
        verify(host, never()).validateRecipes();
        verify(lang, times(2)).send(admin, "rpgu.usage_recipe");
    }

    @Test void reloadSaysOnlyDoneWhenTheRecipesAreFine() {
        when(host.validateRecipes()).thenReturn(List.of());
        CommandSender s = sender(true);

        cmd.onCommand(s, null, "rpgu", new String[]{"reload"});

        InOrder o = inOrder(host, lang);
        o.verify(host).reload();
        o.verify(lang).send(s, "rpgu.reload.done");
        o.verify(host).validateRecipes();
        verifyNoMoreInteractions(lang); // tampoco «Todo en orden»: solo se miraron las recetas
    }

    @Test void reloadListsTheRecipeProblemsAfterDone() {
        when(host.validateRecipes()).thenReturn(List.of("primero"));
        CommandSender s = sender(true);

        cmd.onCommand(s, null, "rpgu", new String[]{"reload"});

        InOrder o = inOrder(host, lang);
        o.verify(host).reload();
        o.verify(lang).send(s, "rpgu.reload.done");
        o.verify(lang).send(s, "rpgu.validate.problem", "problem", "primero");
        verifyNoMoreInteractions(lang);
    }

    @Test void aFailedReloadSaysOnlyTheError() {
        when(host.validateRecipes()).thenReturn(List.of("primero"));
        doThrow(new IllegalStateException("boom")).when(host).reload();
        CommandSender s = sender(true);

        cmd.onCommand(s, null, "rpgu", new String[]{"reload"});

        verify(lang).send(s, "rpgu.reload.error", "error", "boom");
        verifyNoMoreInteractions(lang);
    }

    @Test void helpAndCommandWordsKnowTheNewSubcommands() throws Exception {
        for (String locale : new String[] {"es", "en", "pt_BR"}) {
            try (var in = RpguCommandTest.class.getResourceAsStream("/lang/" + locale + ".yml")) {
                var y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                        new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                assertTrue(y.getString("rpgu.help.player").contains("/rpgu recipes"), locale);
                assertTrue(y.getString("rpgu.help.admin").contains("recipe validate"), locale);
            }
        }
        org.bukkit.plugin.java.JavaPlugin plugin = mock(org.bukkit.plugin.java.JavaPlugin.class);
        when(plugin.getResource("command-words.yml"))
                .thenReturn(RpguCommandTest.class.getResourceAsStream("/command-words.yml"));
        var words = com.sack.rpgroll.common.command.CommandWords.load(plugin);

        assertEquals("recipes", words.canonical("rpgutilities", "recetas"));
        assertEquals("recipes", words.canonical("rpgutilities", "receitas"));
        assertEquals("recipe", words.canonical("rpgutilities", "receta"));
        assertEquals("recipe", words.canonical("rpgutilities", "receita"));
        assertEquals("recetas", words.localized("rpgutilities", "recipes", "es"));
        assertEquals("help", words.canonical("rpgutilities", "help")); // lo demás no cambia
    }

    @Test void blocksValidateListsProblems() {
        when(host.validateBlocks()).thenReturn(List.of("roto"));
        CommandSender s = sender(true);
        cmd.onCommand(s, null, "rpgu", new String[]{"blocks", "validate"});
        verify(lang).send(s, "rpgu.validate.problem", "problem", "roto");
        verify(host, never()).validateRecipes();

        when(host.validateBlocks()).thenReturn(List.of());
        CommandSender t = sender(true);
        cmd.onCommand(t, null, "rpgu", new String[]{"blocks", "validate"});
        verify(lang).send(t, "rpgu.validate.ok", "types", 0);

        CommandSender player = sender(false);
        cmd.onCommand(player, null, "rpgu", new String[]{"blocks", "validate"});
        verify(lang).send(player, "rpgu.no_permission");
        cmd.onCommand(t, null, "rpgu", new String[]{"blocks"});
        verify(lang).send(t, "rpgu.usage_blocks");
        assertEquals(List.of("validate"), cmd.onTabComplete(sender(true), null, "rpgu", new String[]{"blocks", ""}));
    }

    /** La recarga ya leyó las carpetas blocks/: sus problemas se enseñan sin leerlas otra vez. */
    @Test void reloadShowsTheBlockProblemsItReadWithoutReadingAgain() {
        when(host.validateRecipes()).thenReturn(List.of());
        when(host.blockProblems()).thenReturn(List.of("bloque roto"));
        CommandSender s = sender(true);

        cmd.onCommand(s, null, "rpgu", new String[]{"reload"});

        InOrder o = inOrder(host, lang);
        o.verify(host).reload();
        o.verify(lang).send(s, "rpgu.reload.done");
        o.verify(lang).send(s, "rpgu.validate.problem", "problem", "bloque roto");
        verify(host, never()).validateBlocks();
    }

    @Test void restartPendingIsSent() {
        when(host.validateRecipes()).thenReturn(List.of());
        when(host.blockProblems()).thenReturn(List.of("bloque roto"));
        when(host.restartPending()).thenReturn(List.of("crusher", "press"));
        CommandSender s = sender(true);

        cmd.onCommand(s, null, "rpgu", new String[]{"reload"});

        InOrder o = inOrder(host, lang);
        o.verify(host).reload();
        o.verify(lang).send(s, "rpgu.reload.done");
        o.verify(lang).send(s, "rpgu.validate.problem", "problem", "bloque roto");
        o.verify(lang).send(s, "rpgu.blocks.restart_pending", "ids", "crusher, press");
    }

    @Test void recoverGivesHiddenContent() {
        com.sack.rpgroll.utilities.machine.MachineType small = new com.sack.rpgroll.utilities.machine.MachineType(
                new com.sack.rpgroll.utilities.api.MachineSpec("debug_buffer", 1, 2, 1, false),
                com.sack.rpgroll.utilities.energy.EnergyConfig.DEFAULTS, () -> null, () -> null, d -> { });
        when(registry.get("debug_buffer")).thenReturn(Optional.of(small));
        DeviceRow r = new DeviceRow(id, "debug_buffer", null, owner, "TRUSTED", DeviceState.OFF, "{}", false,
                Map.of(0, new byte[]{1}, 9, new byte[]{2}));
        when(repo.loadById(id)).thenReturn(CompletableFuture.completedFuture(Optional.of(r)));
        byte[] hidden = {2};
        when(repo.takeSlots(eq(id), any())).thenReturn(CompletableFuture.completedFuture(Map.of(9, hidden)));
        ItemStack dust = mock(ItemStack.class);
        when(host.item(hidden)).thenReturn(dust);
        ItemStack bound = mock(ItemStack.class);
        when(items.createBound(small, id)).thenReturn(bound);
        CommandSender s = sender(true);
        when(((Player) s).getInventory().addItem(any(ItemStack[].class))).thenReturn(new java.util.HashMap<>());

        cmd.onCommand(s, null, "rpgu", new String[]{"machine", "recover", id.toString()});

        verify(repo).takeSlots(id, java.util.Set.of(2, 3, 4, 5, 7, 8, 9, 10, 11));
        InOrder o = inOrder(repo, ((Player) s).getInventory());
        o.verify(repo).takeSlots(eq(id), any());
        o.verify(((Player) s).getInventory()).addItem(dust);
        o.verify(((Player) s).getInventory()).addItem(bound);
        verify(audit).record(eq("Sack"), eq("device.admin.recover.hidden"), eq(id.toString()), anyString());
    }

    /** Un cajón cuyo archivo se borró: sale lo que cabe y el resto sigue guardado. */
    @Test void recoverOfARemovedDrawerGivesOnlyWhatFits() {
        byte[] iron = {7};
        DeviceRow r = new DeviceRow(id, "borrado", new BlockPos("w", 1, 2, 3), owner, "TRUSTED", DeviceState.OFF, "{}", false,
                Map.of(), Map.of(), Map.of(0, new DeviceRow.BinAmount(iron, 5000)), List.of());
        when(repo.loadById(id)).thenReturn(CompletableFuture.completedFuture(Optional.of(r)));
        when(registry.get("borrado")).thenReturn(Optional.empty());
        ItemStack one = mock(ItemStack.class);
        when(host.item(iron)).thenReturn(one);
        when(one.getMaxStackSize()).thenReturn(64);
        List<Integer> given = new java.util.ArrayList<>();
        when(one.asQuantity(anyInt())).thenAnswer(i -> { given.add(i.getArgument(0)); return mock(ItemStack.class); });
        ItemStack some = mock(ItemStack.class);
        when(some.isSimilar(one)).thenReturn(true);
        when(some.getAmount()).thenReturn(30);
        CommandSender s = sender(true);
        when(((Player) s).getInventory().getStorageContents()).thenReturn(new ItemStack[]{null, some, mock(ItemStack.class)});
        when(repo.takeBin(id, 0, 98)).thenReturn(CompletableFuture.completedFuture(98)); // un hueco y 34 más
        cmd.onCommand(s, null, "rpgu", new String[]{"machine", "recover", id.toString()});
        assertEquals(List.of(64, 34), given);
        verify(audit).record(eq("Sack"), eq("device.admin.recover.hidden"), eq(id.toString()), contains("98"));
    }

    @Test void recoverWithoutHiddenContentDoesNotTouchSlots() {
        when(repo.loadById(id)).thenReturn(CompletableFuture.completedFuture(Optional.of(row(null, false))));
        when(items.createBound(type, id)).thenReturn(mock(ItemStack.class));
        cmd.onCommand(sender(true), null, "rpgu", new String[]{"machine", "recover", id.toString()});
        verify(repo, never()).takeSlots(any(), any());
    }

    /** Colocada y sana: solo lo escondido, sacado de la máquina cargada; la máquina sigue en su sitio. */
    @Test void recoverOnAPlacedMachineGivesOnlyHiddenContent() {
        com.sack.rpgroll.utilities.machine.MachineType small = new com.sack.rpgroll.utilities.machine.MachineType(
                new com.sack.rpgroll.utilities.api.MachineSpec("debug_buffer", 1, 2, 1, false),
                com.sack.rpgroll.utilities.energy.EnergyConfig.DEFAULTS, () -> null, () -> null, d -> { });
        when(registry.get("debug_buffer")).thenReturn(Optional.of(small));
        BlockPos pos = new BlockPos("w", 1, 2, 3);
        DeviceRow r = new DeviceRow(id, "debug_buffer", pos, owner, "TRUSTED", DeviceState.OFF, "{}", false,
                Map.of(9, new byte[]{2}));
        when(repo.loadById(id)).thenReturn(CompletableFuture.completedFuture(Optional.of(r)));
        when(devices.isStale(id, pos, small)).thenReturn(CompletableFuture.completedFuture(false));
        ItemStack dust = mock(ItemStack.class);
        when(devices.takeSlots(id, small.hiddenSlots())).thenReturn(List.of(dust));
        CommandSender s = sender(true);
        when(((Player) s).getInventory().addItem(any(ItemStack[].class))).thenReturn(new java.util.HashMap<>());

        cmd.onCommand(s, null, "rpgu", new String[]{"machine", "recover", id.toString()});

        verify(((Player) s).getInventory()).addItem(dust);
        verify(items, never()).createBound(any(), any());
        verify(repo, never()).takeSlots(any(), any());
        verify(repo, never()).recoverToItemForm(any());
        verify(audit).record(eq("Sack"), eq("device.admin.recover.hidden"), eq(id.toString()), anyString());
        verify(lang).send(s, "rpgu.machine.recovered_hidden", "count", 1, "id", id);
    }

    /** Con su archivo apagado o borrado no se puede dar la máquina, pero sí lo que lleva dentro; el bloque sigue donde estaba. */
    @Test void recoverOnAMachineThatIsOffGivesItsContent() {
        when(registry.get("debug_buffer")).thenReturn(Optional.empty());
        DeviceRow r = new DeviceRow(id, "debug_buffer", new BlockPos("w", 1, 2, 3), owner, "TRUSTED", DeviceState.OFF, "{}", false,
                Map.of(0, new byte[]{1}, 9, new byte[]{2}));
        when(repo.loadById(id)).thenReturn(CompletableFuture.completedFuture(Optional.of(r)));
        byte[] sword = {1};
        when(repo.takeSlots(eq(id), any())).thenReturn(CompletableFuture.completedFuture(Map.of(0, sword)));
        ItemStack item = mock(ItemStack.class);
        when(host.item(sword)).thenReturn(item);
        CommandSender s = sender(true);
        when(((Player) s).getInventory().addItem(any(ItemStack[].class))).thenReturn(new java.util.HashMap<>());

        cmd.onCommand(s, null, "rpgu", new String[]{"machine", "recover", id.toString()});

        verify(repo).takeSlots(id, java.util.Set.of(0, 9));
        verify(((Player) s).getInventory()).addItem(item);
        verify(items, never()).createBound(any(), any());
        verify(repo, never()).recoverToItemForm(any());
        verify(lang).send(s, "rpgu.machine.recovered_hidden", "count", 1, "id", id);
    }
}
