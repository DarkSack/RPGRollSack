package com.sack.rpgroll.traders.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.crafting.api.event.CraftCompleteEvent;
import com.sack.rpgroll.mobs.api.MobDeathEvent;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.util.CraftedTest;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType.SlotType;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

class GoalListenerTest {

    final Player ana = mock(Player.class);
    final List<String> progress = new ArrayList<>();
    final GoalListener.Progress into =
            (player, type, params, amount) -> progress.add(type + " " + params + " " + amount);
    final GoalListener listener = new GoalListener(into);

    static Block block(Material type, int age, int max) {
        Block block = mock(Block.class);
        Ageable data = mock(Ageable.class);
        when(data.getAge()).thenReturn(age);
        when(data.getMaximumAge()).thenReturn(max);
        when(block.getType()).thenReturn(type);
        when(block.getBlockData()).thenReturn(data);
        return block;
    }

    @Test
    void aRipeCropCounts() {
        listener.onBreak(new BlockBreakEvent(block(Material.WHEAT, 7, 7), ana));
        listener.onBreak(new BlockBreakEvent(block(Material.NETHER_WART, 3, 3), ana));
        assertEquals(List.of("HARVEST_CROP {crop=WHEAT} 1", "HARVEST_CROP {crop=NETHER_WART} 1"), progress);
    }

    @Test
    void whatIsNotAHarvest() {
        listener.onBreak(new BlockBreakEvent(block(Material.WHEAT, 3, 7), ana));
        listener.onBreak(new BlockBreakEvent(block(Material.SUGAR_CANE, 15, 15), ana));
        Block stone = mock(Block.class);
        when(stone.getType()).thenReturn(Material.STONE);
        when(stone.getBlockData()).thenReturn(mock(BlockData.class));
        listener.onBreak(new BlockBreakEvent(stone, ana));
        listener.onBreak(new MachineBreakEvent(block(Material.WHEAT, 7, 7), ana, Stacks.plain(Material.IRON_HOE, 1), -1));
        assertEquals(List.of(), progress);
    }

    @Test
    void berriesArePickedNotBroken() {
        PlayerHarvestBlockEvent event = mock(PlayerHarvestBlockEvent.class);
        when(event.getPlayer()).thenReturn(ana);
        Block bush = block(Material.SWEET_BERRY_BUSH, 3, 3);
        when(event.getHarvestedBlock()).thenReturn(bush);
        listener.onHarvest(event);
        assertEquals(List.of("HARVEST_CROP {crop=SWEET_BERRY_BUSH} 1"), progress);
    }

    @Test
    void takingFromTheFurnace() {
        listener.onCook(furnace(InventoryAction.PICKUP_ALL, Stacks.plain(Material.BAKED_POTATO, 12), SlotType.RESULT, 36));
        assertEquals(List.of("COOK_ITEM {item=minecraft:baked_potato} 12"), progress);
    }

    /** FurnaceExtractEvent solo contaría la primera vez: después olvida las recetas. */
    @Test
    void takingFromTheFurnaceInParts() {
        ItemStack potatoes = Stacks.plain(Material.BAKED_POTATO, 9);
        listener.onCook(furnace(InventoryAction.PICKUP_HALF, potatoes, SlotType.RESULT, 36));
        listener.onCook(furnace(InventoryAction.DROP_ONE_SLOT, potatoes, SlotType.RESULT, 36));
        listener.onCook(furnace(InventoryAction.DROP_ALL_SLOT, potatoes, SlotType.RESULT, 36));
        listener.onCook(furnace(InventoryAction.HOTBAR_SWAP, potatoes, SlotType.RESULT, 36));
        listener.onCook(furnace(InventoryAction.MOVE_TO_OTHER_INVENTORY, potatoes, SlotType.RESULT, 36));
        assertEquals(List.of(5, 1, 9, 9, 9), amounts());
    }

    @Test
    void shiftOnTheFurnaceStopsWhenThereIsNoRoom() {
        InventoryClickEvent event = furnace(InventoryAction.MOVE_TO_OTHER_INVENTORY,
                Stacks.plain(Material.BAKED_POTATO, 9), SlotType.RESULT, 0);
        listener.onCook(event);
        event.getWhoClicked().getInventory().getStorageContents()[5] = Stacks.plain(Material.BAKED_POTATO, 60);
        listener.onCook(event);
        assertEquals(List.of(4), amounts());
    }

    @Test
    void whatIsNotTakenFromTheFurnaceDoesNotCount() {
        listener.onCook(furnace(InventoryAction.NOTHING, Stacks.plain(Material.BAKED_POTATO, 9), SlotType.RESULT, 36));
        listener.onCook(furnace(InventoryAction.PICKUP_ALL, null, SlotType.RESULT, 36));
        listener.onCook(furnace(InventoryAction.PICKUP_ALL, Stacks.plain(Material.BAKED_POTATO, 9), SlotType.FUEL, 36));
        InventoryClickEvent table = furnace(InventoryAction.PICKUP_ALL, Stacks.plain(Material.BAKED_POTATO, 9),
                SlotType.RESULT, 36);
        CraftingInventory grid = mock(CraftingInventory.class);
        when(table.getClickedInventory()).thenReturn(grid);
        listener.onCook(table);
        assertEquals(List.of(), progress);
    }

    private List<Integer> amounts() {
        return progress.stream().map(p -> Integer.parseInt(p.substring(p.lastIndexOf(' ') + 1))).toList();
    }

    /** @param free huecos vacíos del inventario; los demás están llenos de piedra */
    private InventoryClickEvent furnace(InventoryAction action, ItemStack item, SlotType slot, int free) {
        InventoryClickEvent event = mock(InventoryClickEvent.class);
        FurnaceInventory furnace = mock(FurnaceInventory.class);
        PlayerInventory inventory = CraftedTest.inventory(free);
        when(ana.getInventory()).thenReturn(inventory);
        when(event.getAction()).thenReturn(action);
        when(event.getClickedInventory()).thenReturn(furnace);
        when(event.getSlotType()).thenReturn(slot);
        when(event.getCurrentItem()).thenReturn(item);
        when(event.getWhoClicked()).thenReturn(ana);
        return event;
    }

    @Test
    void crafting() {
        CraftItemEvent event = CraftedTest.craft(InventoryAction.MOVE_TO_OTHER_INVENTORY,
                Stacks.plain(Material.BREAD, 1), 36, 10, 10, 12);
        listener.onCraft(event);
        listener.onCraft(CraftedTest.craft(InventoryAction.PICKUP_ALL, Stacks.renamed(Material.BREAD, 1), 36, 1));
        listener.onCraft(CraftedTest.craft(InventoryAction.NOTHING, Stacks.plain(Material.BREAD, 1), 36, 1));
        assertEquals(List.of("CRAFT_ITEM {item=minecraft:bread} 10"), progress);
    }

    @Test
    void cancelledEventsDoNotCount() {
        for (Method m : GoalListener.class.getDeclaredMethods()) {
            EventHandler handler = m.getAnnotation(EventHandler.class);
            if (handler != null && Cancellable.class.isAssignableFrom(m.getParameterTypes()[0])) {
                assertTrue(handler.ignoreCancelled(), m.getName());
            }
        }
    }

    @Test
    void craftingStationsCraftAndCook() {
        CraftingGoalListener stations = new CraftingGoalListener(into);
        ItemStack gem = Stacks.rpgItem(Material.EMERALD, "gema", 3);
        stations.onCraft(new CraftCompleteEvent(ana, null, gem, null));
        stations.onCraft(new CraftCompleteEvent(ana, null, Stacks.renamed(Material.BREAD, 1), null));
        assertEquals(List.of("CRAFT_ITEM {item=item:gema} 3", "COOK_ITEM {item=item:gema} 3"), progress);
    }

    @Test
    void mobsWithAKiller() {
        MobsGoalListener mobs = new MobsGoalListener(into);
        MobDefinition rat = mock(MobDefinition.class);
        when(rat.id()).thenReturn("rata");
        mobs.onDeath(new MobDeathEvent(null, rat, null));
        mobs.onDeath(new MobDeathEvent(null, rat, ana));
        assertEquals(List.of("KILL_RPG_MOB {mob=rata} 1"), progress);
    }
}
