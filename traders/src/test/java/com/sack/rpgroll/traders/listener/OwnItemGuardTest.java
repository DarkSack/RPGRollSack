package com.sack.rpgroll.traders.listener;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.Stacks;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Crafter;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.SmithingInventory;
import org.junit.jupiter.api.Test;

/** Una moneda de oro no es una pepita: no se funde, no arde y no sirve de ingrediente. */
class OwnItemGuardTest {

    final OwnItemGuard guard = new OwnItemGuard();
    final ItemStack coin = Stacks.own(Material.GOLD_NUGGET, "moneda_oro", 9);
    final ItemStack nugget = Stacks.plain(Material.GOLD_NUGGET, 9);

    CraftingInventory craft(ItemStack... matrix) {
        PrepareItemCraftEvent event = mock(PrepareItemCraftEvent.class);
        CraftingInventory table = mock(CraftingInventory.class);
        when(event.getInventory()).thenReturn(table);
        when(table.getMatrix()).thenReturn(matrix);
        guard.onCraft(event);
        return table;
    }

    @Test
    void theCraftingTable() {
        verify(craft(null, coin)).setResult(null);
        verify(craft(null, nugget), never()).setResult(null);
    }

    CrafterCraftEvent crafter(ItemStack... contents) {
        CrafterCraftEvent event = mock(CrafterCraftEvent.class);
        Block block = mock(Block.class);
        Crafter crafter = mock(Crafter.class);
        Inventory inventory = mock(Inventory.class);
        when(event.getBlock()).thenReturn(block);
        when(block.getState(false)).thenReturn(crafter);
        when(crafter.getInventory()).thenReturn(inventory);
        when(inventory.getContents()).thenReturn(contents);
        guard.onCrafter(event);
        return event;
    }

    @Test
    void theCrafter() {
        verify(crafter(null, coin)).setCancelled(true);
        verify(crafter(null, nugget), never()).setCancelled(true);
    }

    PrepareSmithingEvent smith(ItemStack... contents) {
        PrepareSmithingEvent event = mock(PrepareSmithingEvent.class);
        SmithingInventory table = mock(SmithingInventory.class);
        when(event.getInventory()).thenReturn(table);
        when(table.getContents()).thenReturn(contents);
        guard.onSmith(event);
        return event;
    }

    @Test
    void theSmithingTable() {
        verify(smith(null, coin, null)).setResult(null);
        verify(smith(null, nugget, null), never()).setResult(null);
    }

    @Test
    void theFurnace() {
        BlockCookEvent cook = mock(BlockCookEvent.class);
        when(cook.getSource()).thenReturn(nugget);
        guard.onCook(cook);
        verify(cook, never()).setCancelled(true);
        when(cook.getSource()).thenReturn(coin);
        guard.onCook(cook);
        verify(cook).setCancelled(true);

        FurnaceBurnEvent burn = mock(FurnaceBurnEvent.class);
        when(burn.getFuel()).thenReturn(nugget);
        guard.onBurn(burn);
        verify(burn, never()).setCancelled(true);
        when(burn.getFuel()).thenReturn(coin);
        guard.onBurn(burn);
        verify(burn).setCancelled(true);
    }
}
