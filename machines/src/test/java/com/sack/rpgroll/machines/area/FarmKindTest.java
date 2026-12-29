package com.sack.rpgroll.machines.area;

import com.sack.rpgroll.common.crop.CropAdapter;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La Granja con un cultivo de otro plugin en su área. */
class FarmKindTest {

    private final Block tomato = mock(Block.class);
    private final Player owner = mock(Player.class);
    private final AreaContext context = mock(AreaContext.class);
    private final AreaMachine machine = new AreaMachine("farm", "world", 0, 64, 0, new UUID(0, 1), "Ana");

    private int work(boolean others, boolean ripe, List<ItemStack> crop) {
        Block air = mock(Block.class);
        when(air.getType()).thenReturn(Material.AIR);
        when(tomato.getType()).thenReturn(Material.TRIPWIRE);
        World world = mock(World.class);
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(air);
        when(world.getBlockAt(1, 64, 1)).thenReturn(tomato);
        Block block = mock(Block.class);
        when(block.getWorld()).thenReturn(world);
        when(context.random()).thenReturn(new Random(1));
        FarmKind farm = new FarmKind(others);
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("upgrades.area.levels", List.of(java.util.Map.of("value", 5)));
        farm.load(yaml, text -> { });
        machine.credit(1);
        try (MockedStatic<CropAdapter> crops = mockStatic(CropAdapter.class)) {
            crops.when(() -> CropAdapter.find(any())).thenReturn(Optional.empty());
            crops.when(() -> CropAdapter.find(tomato)).thenReturn(Optional.of(new CropAdapter.State("tomato", ripe)));
            crops.when(() -> CropAdapter.reap(tomato, owner)).thenReturn(crop);
            return farm.work(machine, block, owner, 5, context);
        }
    }

    @Test
    void harvestsARipeOneIntoItsBuffer() {
        ItemStack item = mock(ItemStack.class);
        assertEquals(1, work(true, true, List.of(item)));
        assertEquals(List.of(item), machine.buffer());
        verify(context, never()).breakAs(any(), any(), any());
    }

    @Test
    void waitsForAGreenOneAndSkipsAProtectedOne() {
        assertEquals(0, work(true, false, List.of()));
        assertEquals(0, work(true, true, List.of()));
        assertEquals(1, machine.credit(), 1e-9);
    }

    @Test
    void anOldLibIsNotAsked() {
        assertEquals(0, work(false, true, List.of(mock(ItemStack.class))));
        assertEquals(List.of(), machine.buffer());
    }
}
