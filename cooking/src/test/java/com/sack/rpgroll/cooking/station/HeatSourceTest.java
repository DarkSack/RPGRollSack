package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Heat;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Lightable;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HeatSourceTest {

    private static YamlConfiguration yaml(String name) {
        return YamlConfiguration.loadConfiguration(new File("src/main/resources/stations/" + name));
    }

    private static Block block(Material type, Boolean lit) {
        Block block = mock(Block.class);
        when(block.getType()).thenReturn(type);
        BlockData data = lit == null ? mock(BlockData.class) : mock(Lightable.class);
        if (lit != null) {
            when(((Lightable) data).isLit()).thenReturn(lit);
        }
        when(block.getBlockData()).thenReturn(data);
        return block;
    }

    @ParameterizedTest
    @CsvSource({"CAMPFIRE,true,LOW", "CAMPFIRE,false,NONE", "FURNACE,true,MEDIUM", "FURNACE,false,NONE", "SMOKER,true,MEDIUM",
            "MAGMA_BLOCK,,MEDIUM", "LAVA,,HIGH", "SOUL_CAMPFIRE,true,HIGH", "STONE,,NONE"})
    void bundledTable(Material type, Boolean lit, Heat expected) {
        assertEquals(expected, HeatSource.load(yaml("_heat.yml")).at(block(type, lit)));
    }

    @Test
    void fuelTable() {
        Map<Material, Integer> fuel = HeatSource.fuel(yaml("_fuel.yml"),
                tag -> tag.equals("logs") ? Set.of(Material.OAK_LOG) : Set.of(Material.OAK_PLANKS));
        assertEquals(1600, fuel.get(Material.COAL));
        assertEquals(300, fuel.get(Material.OAK_LOG));
        assertEquals(300, fuel.get(Material.OAK_PLANKS));
        assertEquals(6, fuel.size(), () -> List.copyOf(fuel.keySet()).toString());
    }
}
