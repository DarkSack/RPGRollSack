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

    UUID id = UUID.randomUUID();
    UUID owner = UUID.randomUUID();
    DeviceType type = mock(DeviceType.class);

    @BeforeEach void setUp() {
        when(type.id()).thenReturn("debug_buffer");
        when(registry.get("debug_buffer")).thenReturn(Optional.of(type));
        when(db.dialect()).thenReturn(com.sack.rpgroll.utilities.storage.Dialect.SQLITE);
        when(db.sqliteFile()).thenReturn(dir.resolve("data.db").toAbsolutePath().normalize());
        var admin = new RpguAdminCommands(lang, dir, db, repo, index, devices, audit, items,
                registry, mock(UtilitiesScheduler.class), Runnable::run, mock(RpguAdminCommands.Host.class));
        cmd = new RpguCommand(lang, repo, mock(TrustRepository.class), Runnable::run, p -> { }, admin);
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
}
