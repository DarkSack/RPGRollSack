package com.sack.rpgroll.dungeons.instance;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlotCleanerTest {

    private final World world = mock(World.class);
    private final BoundingBox area = new BoundingBox(0, 0, 0, 20, 20, 20);
    private final Map<UUID, Player> online = new HashMap<>();
    private final Zombie zombie = mock(Zombie.class);

    private Player player(double x) {
        Player player = mock(Player.class);
        UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenReturn(new Location(world, x, 5, 5));
        online.put(id, player);
        return player;
    }

    private PlotCleaner cleaner(boolean keepInventory) {
        return new PlotCleaner(keepInventory, online::get);
    }

    private void around(Entity... entities) {
        when(world.getNearbyEntities(area)).thenReturn(List.of(entities));
    }

    @Test
    void cleanerRefusesWithMemberInside() {
        Player member = player(5);
        around(zombie, member);

        assertFalse(cleaner(true).clean(world, area, List.of(member.getUniqueId())));
        verify(zombie, never()).remove();
    }

    @Test
    void cleanerRemovesEverythingButPlayers() {
        Player member = player(500);
        Player visitor = player(5);
        around(zombie, visitor);

        assertTrue(cleaner(true).clean(world, area, List.of(member.getUniqueId())));
        verify(zombie).remove();
        verify(visitor, never()).remove();
    }

    @Test
    void cleanerReturnsPlayerItemsWhenKeepInventoryOff() {
        Player owner = player(500);
        PlayerInventory bag = mock(PlayerInventory.class);
        when(owner.getInventory()).thenReturn(bag);
        ItemStack sword = mock(ItemStack.class);
        ItemStack apples = mock(ItemStack.class);
        when(bag.addItem(sword)).thenReturn(new HashMap<>());
        HashMap<Integer, ItemStack> full = new HashMap<>(Map.of(0, apples));
        when(bag.addItem(apples)).thenReturn(full);
        Item first = item(owner.getUniqueId(), sword);
        Item second = item(owner.getUniqueId(), apples);
        Item stray = item(null, mock(ItemStack.class));
        around(first, second, stray);

        assertTrue(cleaner(false).clean(world, area, List.of(owner.getUniqueId())));

        verify(bag).addItem(sword);
        verify(world).dropItem(owner.getLocation(), apples);
        verify(first).remove();
        verify(second).remove();
        verify(stray).remove();
    }

    @Test
    void withKeepInventoryItemsAreJustRemoved() {
        Player owner = player(500);
        Item dropped = item(owner.getUniqueId(), mock(ItemStack.class));
        around(dropped);

        cleaner(true).clean(world, area, List.of(owner.getUniqueId()));

        verify(dropped).remove();
        verify(owner, never()).getInventory();
        verify(world, never()).dropItem(any(Location.class), any(ItemStack.class));
    }

    private static Item item(UUID thrower, ItemStack stack) {
        Item item = mock(Item.class);
        when(item.getThrower()).thenReturn(thrower);
        when(item.getItemStack()).thenReturn(stack);
        return item;
    }
}
