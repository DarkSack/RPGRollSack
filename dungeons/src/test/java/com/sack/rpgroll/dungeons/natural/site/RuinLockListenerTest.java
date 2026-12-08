package com.sack.rpgroll.dungeons.natural.site;

import com.sack.rpgroll.common.lang.LangManager;

import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RuinLockListenerTest {

    private final NaturalSites sites = mock(NaturalSites.class);
    private final LangManager lang = mock(LangManager.class);
    private final RuinLockListener listener = new RuinLockListener(sites, lang);
    private final Player player = mock(Player.class);

    private Chest chest(boolean locked) {
        Block block = mock(Block.class);
        when(sites.isLockedContainer(block)).thenReturn(locked);
        Chest chest = mock(Chest.class);
        when(chest.getBlock()).thenReturn(block);
        return chest;
    }

    private InventoryOpenEvent open(InventoryHolder holder) {
        Inventory inventory = mock(Inventory.class);
        when(inventory.getHolder()).thenReturn(holder);
        InventoryOpenEvent event = mock(InventoryOpenEvent.class);
        when(event.getInventory()).thenReturn(inventory);
        when(event.getPlayer()).thenReturn(player);
        listener.onOpen(event);
        return event;
    }

    @Test
    void openingLockedChestIsCancelledWithMessage() {
        InventoryOpenEvent event = open(chest(true));

        verify(event).setCancelled(true);
        verify(lang).send(player, "natural.locked");
    }

    @Test
    void openingUnlockedChestPasses() {
        InventoryOpenEvent event = open(chest(false));

        verify(event, never()).setCancelled(anyBoolean());
        verify(lang, never()).send(player, "natural.locked");
    }

    @Test
    void breakingLockedChestIsCancelled() {
        Chest locked = chest(true);
        BlockBreakEvent event = new BlockBreakEvent(locked.getBlock(), player);
        listener.onBreak(event);
        assertEquals(true, event.isCancelled());

        BlockBreakEvent other = new BlockBreakEvent(chest(false).getBlock(), player);
        listener.onBreak(other);
        assertEquals(false, other.isCancelled());
    }

    @Test
    void hopperCannotPullFromLockedChest() {
        Chest locked = chest(true);
        Inventory source = mock(Inventory.class);
        when(source.getHolder()).thenReturn(locked);
        InventoryMoveItemEvent event = mock(InventoryMoveItemEvent.class);
        when(event.getSource()).thenReturn(source);

        listener.onMove(event);

        verify(event).setCancelled(true);
    }

    @Test
    void explosionSparesLockedChestOnly() {
        Block locked = chest(true).getBlock();
        Block free = chest(false).getBlock();
        Block stone = mock(Block.class);
        List<Block> blocks = new ArrayList<>(List.of(locked, free, stone));
        EntityExplodeEvent event = mock(EntityExplodeEvent.class);
        when(event.blockList()).thenReturn(blocks);

        listener.onEntityExplode(event);

        assertEquals(List.of(free, stone), blocks);
    }

    @Test
    void doubleChestWithOneLockedHalfIsLocked() {
        DoubleChest both = mock(DoubleChest.class);
        Chest left = chest(false);
        Chest right = chest(true);
        when(both.getLeftSide()).thenReturn(left);
        when(both.getRightSide()).thenReturn(right);

        InventoryOpenEvent event = open(both);

        verify(event).setCancelled(true);
    }
}
