package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.block.WorldSpec;
import com.sack.rpgroll.utilities.world.BlockActions.Action;
import com.sack.rpgroll.utilities.world.BlockActions.Cost;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BlockActionsTest {
    private static Action find(String item, String block, boolean air, int honey) {
        return BlockActions.find(item, block, air, honey, m -> Material.getMaterial(m) != null, WorldSpec.ACTIONS);
    }

    private static void turns(String item, String block, String to) {
        assertEquals(to, find(item, block, true, 0).to(), item + " en " + block);
    }

    @Test void hoesAndShovels() {
        for (String b : new String[] {"GRASS_BLOCK", "DIRT", "DIRT_PATH"}) turns("IRON_HOE", b, "FARMLAND");
        turns("IRON_HOE", "COARSE_DIRT", "DIRT");
        assertEquals(new Action("till", "DIRT", Cost.DAMAGE, "HANGING_ROOTS", 1), find("IRON_HOE", "ROOTED_DIRT", false, 0));
        assertNull(find("IRON_HOE", "DIRT", false, 0)); // algo encima
        assertNull(find("IRON_HOE", "STONE", true, 0));
        for (String b : new String[] {"GRASS_BLOCK", "DIRT", "PODZOL", "MYCELIUM", "COARSE_DIRT", "ROOTED_DIRT"}) turns("STONE_SHOVEL", b, "DIRT_PATH");
        assertNull(find("STONE_SHOVEL", "DIRT", false, 0));
    }

    @Test void axes() {
        turns("GOLDEN_AXE", "OAK_LOG", "STRIPPED_OAK_LOG");
        turns("GOLDEN_AXE", "CRIMSON_HYPHAE", "STRIPPED_CRIMSON_HYPHAE");
        turns("GOLDEN_AXE", "BAMBOO_BLOCK", "STRIPPED_BAMBOO_BLOCK");
        assertNull(find("GOLDEN_AXE", "STRIPPED_OAK_LOG", true, 0));
        turns("GOLDEN_AXE", "WAXED_COPPER_BLOCK", "COPPER_BLOCK");
        turns("GOLDEN_AXE", "WAXED_OXIDIZED_COPPER", "OXIDIZED_COPPER"); // la cera primero
        turns("GOLDEN_AXE", "OXIDIZED_COPPER", "WEATHERED_COPPER");
        turns("GOLDEN_AXE", "WEATHERED_COPPER", "EXPOSED_COPPER");
        turns("GOLDEN_AXE", "EXPOSED_COPPER", "COPPER_BLOCK");
        turns("GOLDEN_AXE", "EXPOSED_CUT_COPPER_STAIRS", "CUT_COPPER_STAIRS");
        turns("GOLDEN_AXE", "WAXED_COPPER_TRAPDOOR", "COPPER_TRAPDOOR");
        assertNull(find("GOLDEN_AXE", "COPPER_BLOCK", true, 0));
        assertNull(find("GOLDEN_PICKAXE", "OAK_LOG", true, 0)); // acaba en AXE, pero no es un hacha
    }

    @Test void honeycombAndTwoPieceCopper() {
        assertEquals(new Action("wax", "WAXED_COPPER_BLOCK", Cost.ITEM, null, 0), find("HONEYCOMB", "COPPER_BLOCK", true, 0));
        turns("HONEYCOMB", "OXIDIZED_COPPER", "WAXED_OXIDIZED_COPPER");
        assertNull(find("HONEYCOMB", "WAXED_COPPER_BLOCK", true, 0));
        assertNull(find("HONEYCOMB", "STONE", true, 0));
        for (String b : new String[] {"COPPER_DOOR", "COPPER_CHEST", "COPPER_GOLEM_STATUE"}) {
            assertNull(find("HONEYCOMB", b, true, 0), b);
            assertNull(find("IRON_AXE", "WAXED_" + b, true, 0), b);
            assertNull(find("IRON_AXE", "OXIDIZED_" + b, true, 0), b);
        }
    }

    @Test void hivesAndBoneMeal() {
        assertEquals(new Action("harvest_hive", null, Cost.DAMAGE, "HONEYCOMB", 3), find("SHEARS", "BEEHIVE", true, 5));
        assertEquals(new Action("harvest_hive", null, Cost.ITEM, "HONEY_BOTTLE", 1), find("GLASS_BOTTLE", "BEE_NEST", true, 5));
        assertNull(find("SHEARS", "BEEHIVE", true, 4));
        assertNull(find("SHEARS", "STONE", true, 5));
        assertEquals(new Action("bone_meal", null, Cost.ITEM, null, 0), find("BONE_MEAL", "WHEAT", true, 0));
        assertNull(find("STICK", "DIRT", true, 0));
    }

    @Test void onlyTheActionsOfItsFile() {
        assertNull(BlockActions.find("IRON_HOE", "DIRT", true, 0, m -> true, Set.of("path")));
        assertEquals("path", BlockActions.find("IRON_SHOVEL", "DIRT", true, 0, m -> true, Set.of("path")).name());
    }

    @Test void whichItemsAreForSomething() {
        for (String s : new String[] {"IRON_HOE", "IRON_AXE", "IRON_SHOVEL", "SHEARS", "GLASS_BOTTLE", "HONEYCOMB", "BONE_MEAL"}) {
            assertEquals(true, BlockActions.useful(s, WorldSpec.ACTIONS), s);
        }
        assertEquals(false, BlockActions.useful("IRON_PICKAXE", WorldSpec.ACTIONS));
        assertEquals(false, BlockActions.useful("IRON_HOE", Set.of("path", "strip")));
        assertEquals(true, BlockActions.useful("IRON_AXE", Set.of("scrape")));
    }
}
