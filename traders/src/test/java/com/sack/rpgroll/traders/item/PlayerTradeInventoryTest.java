package com.sack.rpgroll.traders.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

class PlayerTradeInventoryTest {

    final ItemStack[] slots = new ItemStack[36];
    final Player player = mock(Player.class);
    final PlayerTradeInventory inv;

    PlayerTradeInventoryTest() {
        when(player.isConnected()).thenReturn(true);
        PlayerInventory pi = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(pi);
        when(pi.getStorageContents()).thenAnswer(i -> slots.clone());
        doAnswer(i -> {
            ItemStack[] next = i.getArgument(0);
            System.arraycopy(next, 0, slots, 0, slots.length);
            return null;
        }).when(pi).setStorageContents(any());
        inv = new PlayerTradeInventory(player, new ItemMatcher(new ItemFactory((ref, amount) -> Optional.empty())));
    }

    void fillWithStone() {
        for (int i = 0; i < slots.length; i++) {
            slots[i] = Stacks.plain(Material.STONE, 64);
        }
    }

    @Test
    void neverGivesToSomeoneWhoLeftOrIsDead() {
        List<ItemStack> emerald = List.of(Stacks.plain(Material.EMERALD, 1));
        when(player.isDead()).thenReturn(true);
        assertThrows(IllegalStateException.class, () -> inv.give(emerald));
        when(player.isDead()).thenReturn(false);
        when(player.isConnected()).thenReturn(false);
        assertThrows(IllegalStateException.class, () -> inv.give(emerald));
    }

    @Test
    void countOnlyCountsPlain() {
        slots[0] = Stacks.plain(Material.RAW_IRON, 5);
        slots[3] = Stacks.renamed(Material.RAW_IRON, 9);
        slots[7] = Stacks.plain(Material.RAW_IRON, 4);
        assertEquals(9, inv.count(ItemRef.parse("raw_iron")));
    }

    @Test
    void canFitAccountsForPaidSlots() {
        fillWithStone();
        slots[10] = Stacks.plain(Material.RAW_IRON, 8);
        List<ItemStackDef> paid = List.of(new ItemStackDef(ItemRef.parse("raw_iron"), 8));
        assertTrue(inv.canFit(List.of(Stacks.plain(Material.EMERALD, 2)), paid));
        assertFalse(inv.canFit(List.of(Stacks.plain(Material.EMERALD, 2)), List.of()));
    }

    @Test
    void fullInventoryCannotFit() {
        fillWithStone();
        assertFalse(inv.canFit(List.of(Stacks.plain(Material.EMERALD, 1)), List.of()));
    }

    @Test
    void stacksOntoSimilarItems() {
        fillWithStone();
        slots[5] = Stacks.plain(Material.EMERALD, 60);
        assertTrue(inv.canFit(List.of(Stacks.plain(Material.EMERALD, 4)), List.of()));
        assertFalse(inv.canFit(List.of(Stacks.plain(Material.EMERALD, 5)), List.of()));
    }

    @Test
    void partiallyPaidSlotDoesNotFreeIt() {
        fillWithStone();
        slots[10] = Stacks.plain(Material.RAW_IRON, 9);
        assertFalse(inv.canFit(List.of(Stacks.plain(Material.EMERALD, 2)),
                List.of(new ItemStackDef(ItemRef.parse("raw_iron"), 8))));
    }

    @Test
    void takeReturnsExactStacksAcrossSlots() {
        slots[0] = Stacks.plain(Material.RAW_IRON, 5);
        slots[1] = Stacks.renamed(Material.RAW_IRON, 64);
        slots[2] = Stacks.plain(Material.RAW_IRON, 5);
        List<ItemStack> taken = inv.take(ItemRef.parse("raw_iron"), 8);
        assertEquals(List.of("RAW_IRON|null|nullx5", "RAW_IRON|null|nullx3"),
                taken.stream().map(Stacks::describe).toList());
        assertEquals(List.of("-", "RAW_IRON|renamed|nullx64", "RAW_IRON|null|nullx2"),
                Arrays.stream(slots).limit(3).map(Stacks::describe).toList());
    }
}
