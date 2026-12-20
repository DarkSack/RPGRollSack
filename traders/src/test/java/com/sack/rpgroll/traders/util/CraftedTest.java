package com.sack.rpgroll.traders.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.Stacks;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

public class CraftedTest {

    /** @param free huecos vacíos del inventario; los demás están llenos de piedra */
    public static CraftItemEvent craft(InventoryAction action, ItemStack result, int free, Integer... matrix) {
        CraftItemEvent event = mock(CraftItemEvent.class);
        CraftingInventory grid = mock(CraftingInventory.class);
        HumanEntity who = mock(org.bukkit.entity.Player.class);
        PlayerInventory inventory = inventory(free);
        ItemStack[] wheat = Arrays.stream(matrix).map(n -> n == 0 ? null : Stacks.plain(Material.WHEAT, n))
                .toArray(ItemStack[]::new);
        when(event.getAction()).thenReturn(action);
        when(event.getInventory()).thenReturn(grid);
        when(event.getWhoClicked()).thenReturn(who);
        when(who.getInventory()).thenReturn(inventory);
        when(grid.getMatrix()).thenReturn(wheat);
        when(grid.getResult()).thenReturn(result);
        return event;
    }

    /** @param free huecos vacíos; los demás están llenos de piedra */
    public static PlayerInventory inventory(int free) {
        PlayerInventory inventory = mock(PlayerInventory.class);
        ItemStack[] slots = new ItemStack[36];
        Arrays.setAll(slots, i -> i < free ? null : Stacks.plain(Material.STONE, 64));
        when(inventory.getStorageContents()).thenReturn(slots);
        return inventory;
    }

    static int shift(int yield, int free, Integer... matrix) {
        return Crafted.amount(craft(InventoryAction.MOVE_TO_OTHER_INVENTORY, Stacks.plain(Material.BREAD, yield), free,
                matrix));
    }

    @Test
    void aNormalClickIsOneCraft() {
        assertEquals(1, Crafted.amount(craft(InventoryAction.PICKUP_ALL, Stacks.plain(Material.BREAD, 1), 36, 10, 10, 10)));
        assertEquals(4, Crafted.amount(craft(InventoryAction.PICKUP_ALL, Stacks.plain(Material.BREAD, 4), 36, 10)));
    }

    @Test
    void shiftTakesAsManyAsTheIngredientsAllow() {
        assertEquals(10, shift(1, 36, 10, 0, 10, 12));
        assertEquals(8, shift(4, 36, 2));
    }

    @Test
    void shiftStopsWhenThereIsNoRoom() {
        CraftItemEvent event = craft(InventoryAction.MOVE_TO_OTHER_INVENTORY, Stacks.plain(Material.BREAD, 1), 0, 10);
        event.getWhoClicked().getInventory().getStorageContents()[5] = Stacks.plain(Material.BREAD, 61);
        assertEquals(3, Crafted.amount(event));
        assertEquals(0, shift(1, 0, 10));
    }

    @Test
    void nothingIsNothing() {
        assertEquals(0, Crafted.amount(craft(InventoryAction.NOTHING, Stacks.plain(Material.BREAD, 1), 36, 10)));
        assertEquals(0, Crafted.amount(craft(InventoryAction.PICKUP_ALL, null, 36, 10)));
    }
}
