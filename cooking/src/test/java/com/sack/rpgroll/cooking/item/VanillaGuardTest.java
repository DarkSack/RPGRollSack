package com.sack.rpgroll.cooking.item;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import io.papermc.paper.event.player.PlayerPurchaseEvent;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Crafter;
import org.bukkit.entity.Player;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.StonecutterInventory;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VanillaGuardTest {

    private final VanillaGuard guard = new VanillaGuard();
    private final ItemStack flour = Stacks.own("flour", 1);
    private final ItemStack egg = Stacks.plain(Material.EGG, 1);

    private static ShapelessRecipe recipe(String key) {
        ShapelessRecipe recipe = mock(ShapelessRecipe.class);
        when(recipe.getKey()).thenReturn(NamespacedKey.fromString(key));
        return recipe;
    }

    /** La mesa con ese ítem y esa receta; devuelve su inventario. */
    private CraftingInventory craft(ShapelessRecipe recipe, ItemStack item) {
        CraftingInventory table = mock(CraftingInventory.class);
        when(table.getMatrix()).thenReturn(new ItemStack[]{null, item});
        PrepareItemCraftEvent e = mock(PrepareItemCraftEvent.class);
        when(e.getInventory()).thenReturn(table);
        when(e.getRecipe()).thenReturn(recipe);
        guard.onCraft(e);
        return table;
    }

    @Test
    void craftingTable() {
        verify(craft(recipe("minecraft:thing"), flour)).setResult(null);
        verify(craft(null, flour)).setResult(null); // reparar dos utensilios gastados
        verify(craft(recipe("minecraft:thing"), egg), never()).setResult(any());
        verify(craft(recipe("rpgroll_cooking:knife_iron"), flour), never()).setResult(any());
    }

    @Test
    void anvil() {
        AnvilInventory anvil = mock(AnvilInventory.class);
        when(anvil.getContents()).thenReturn(new ItemStack[]{flour, null, null});
        PrepareResultEvent e = mock(PrepareResultEvent.class);
        when(e.getInventory()).thenReturn(anvil);
        guard.onPrepareResult(e);
        verify(e).setResult(null);
    }

    @Test
    void stonecutter() {
        StonecutterInventory cutter = mock(StonecutterInventory.class);
        when(cutter.getContents()).thenReturn(new ItemStack[]{flour, null});
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClickedInventory()).thenReturn(cutter);
        when(e.getSlotType()).thenReturn(InventoryType.SlotType.RESULT);
        guard.onResultClick(e);
        verify(e).setCancelled(true);

        InventoryClickEvent chest = mock(InventoryClickEvent.class);
        Inventory inventory = mock(Inventory.class);
        when(inventory.getContents()).thenReturn(new ItemStack[]{flour});
        when(chest.getClickedInventory()).thenReturn(inventory);
        when(chest.getSlotType()).thenReturn(InventoryType.SlotType.CONTAINER);
        guard.onResultClick(chest);
        verify(chest, never()).setCancelled(true);
    }

    @Test
    void furnaceFuel() {
        for (ItemStack fuel : new ItemStack[]{flour, egg}) {
            FurnaceBurnEvent e = mock(FurnaceBurnEvent.class);
            when(e.getFuel()).thenReturn(fuel);
            Block furnace = mock(Block.class);
            when(e.getBlock()).thenReturn(furnace);
            guard.onBurn(e);
            verify(e, fuel == flour ? org.mockito.Mockito.times(1) : never()).setCancelled(true);
        }
    }

    @Test
    void villager() {
        MerchantInventory merchant = mock(MerchantInventory.class);
        when(merchant.getItem(1)).thenReturn(flour);
        InventoryView view = mock(InventoryView.class);
        when(view.getTopInventory()).thenReturn(merchant);
        Player player = mock(Player.class);
        when(player.getOpenInventory()).thenReturn(view);
        PlayerPurchaseEvent e = mock(PlayerPurchaseEvent.class);
        when(e.getPlayer()).thenReturn(player);
        guard.onTrade(e);
        verify(e).setCancelled(true);
    }

    @Test
    void crafterBlock() {
        for (String key : new String[]{"minecraft:thing", "rpgroll_cooking:knife_iron"}) {
            Inventory inventory = mock(Inventory.class);
            when(inventory.getContents()).thenReturn(new ItemStack[]{flour});
            Crafter crafter = mock(Crafter.class);
            when(crafter.getInventory()).thenReturn(inventory);
            Block block = mock(Block.class);
            when(block.getState(false)).thenReturn((BlockState) crafter);
            CrafterCraftEvent e = mock(CrafterCraftEvent.class);
            ShapelessRecipe recipe = recipe(key);
            when(e.getRecipe()).thenReturn(recipe);
            when(e.getBlock()).thenReturn(block);
            guard.onCrafter(e);
            verify(e, key.startsWith("minecraft") ? org.mockito.Mockito.times(1) : never()).setCancelled(true);
        }
    }
}
