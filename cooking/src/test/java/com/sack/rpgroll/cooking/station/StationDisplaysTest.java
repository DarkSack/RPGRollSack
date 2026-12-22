package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StationDisplaysTest {

    private final World world = new World();
    private final StationDisplays displays = new StationDisplays((id, lit) -> mock(ItemStack.class));

    private ItemDisplay display(Block block, boolean ours) {
        ItemDisplay display = mock(ItemDisplay.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(pdc.has(any(), any())).thenReturn(ours);
        when(display.getPersistentDataContainer()).thenReturn(pdc);
        when(display.isValid()).thenReturn(true);
        Location at = mock(Location.class);
        when(at.getBlock()).thenReturn(block);
        when(display.getLocation()).thenReturn(at);
        return display;
    }

    @Test
    void keepsOnePerStationAndNoOrphans() {
        Station mill = world.place(StationKind.MILL);
        ItemDisplay first = display(mill.block(), true);
        ItemDisplay second = display(mill.block(), true);
        ItemDisplay orphan = display(world.block(5, 64, 5), true);
        ItemDisplay foreign = display(world.block(6, 64, 5), false);
        when(world.chunk.getEntities()).thenReturn(new Entity[]{first});
        displays.reconcile(List.of(first, second, orphan, foreign), List.of(mill), world.service::at);
        verify(first, never()).remove();
        verify(second).remove();
        verify(orphan).remove();
        verify(foreign, never()).remove();
        verify(first).setItemStack(any());
        verify(world.world, never()).spawn(any(), any(Class.class), any(java.util.function.Consumer.class));
    }

    @Test
    void spawnsTheMissingOne() {
        Station mill = world.place(StationKind.MILL);
        when(world.chunk.getEntities()).thenReturn(new Entity[0]);
        displays.reconcile(List.of(), List.of(mill), world.service::at);
        verify(world.world).spawn(any(Location.class), any(Class.class), any(java.util.function.Consumer.class));
    }
}
