package com.sack.rpgroll.combat.weapon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.combat.config.WeaponParser;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

class WeaponRecipesTest {

    private static WeaponDef weapon(String id, String recipe) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("id: " + id + "\nfamily: katana\nitem:\n  material: IRON_SWORD\n" + recipe);
        return new WeaponParser().parse(config);
    }

    private static String error(String recipe) {
        return assertThrows(IllegalArgumentException.class, () -> weapon("blade", recipe)).getMessage();
    }

    @Test
    void readsBothRecipes() throws Exception {
        WeaponDef.Craft craft = weapon("blade", "  craft:\n    shape: [\" I\", \"N \"]\n    keys: {I: IRON_INGOT, N: STICK}\n")
                .item().craft();
        assertEquals(List.of(" I", "N "), craft.shape());
        assertEquals(Map.of('I', Material.IRON_INGOT, 'N', Material.STICK), craft.keys());
        WeaponDef forged = weapon("wind", "  forge: {base: Blade, template: BREEZE_ROD, addition: DIAMOND}\n");
        assertNull(forged.item().craft());
        assertEquals(new WeaponDef.Forge("blade", Material.BREEZE_ROD, Material.DIAMOND), forged.item().forge());
    }

    @Test
    void aBrokenRecipeSaysWhichWeaponAndWhy() {
        assertTrue(error("  craft: {shape: [\"II\", \"I\"], keys: {I: STICK}}\n").contains("blade: craft.shape"));
        assertTrue(error("  craft: {shape: [\"IIII\"], keys: {I: STICK}}\n").contains("craft.shape"));
        assertTrue(error("  craft: {shape: [\"IX\"], keys: {I: STICK}}\n").contains("craft.keys"));
        assertTrue(error("  craft: {shape: [\"I\"], keys: {I: STICK, X: STICK}}\n").contains("craft.keys"));
        assertTrue(error("  craft: {shape: [\"I\"], keys: {I: MITHRIL}}\n").contains("MITHRIL"));
        assertTrue(error("  forge: {template: STICK, addition: STICK}\n").contains("base"));
    }

    @Test
    void forgingNeedsTheRightWeaponAndBothMaterials() throws Exception {
        List<Weapon> weapons = List.of(new Weapon(weapon("blade", ""), null),
                new Weapon(weapon("wind", "  forge: {base: blade, template: BREEZE_ROD, addition: DIAMOND}\n"), null));
        assertEquals(Optional.of(weapons.get(1)),
                WeaponRecipes.forged(weapons, "blade", Material.BREEZE_ROD, Material.DIAMOND));
        assertEquals(Optional.empty(), WeaponRecipes.forged(weapons, "wind", Material.BREEZE_ROD, Material.DIAMOND));
        assertEquals(Optional.empty(), WeaponRecipes.forged(weapons, "blade", Material.DIAMOND, Material.BREEZE_ROD));
    }

    @Test
    void ourModelsNeedThePackAndOthersDoNot() {
        assertNull(WeaponItems.shown("rpgroll_combat:iron_katana", false));
        assertEquals("rpgroll_combat:iron_katana", WeaponItems.shown("rpgroll_combat:iron_katana", true).asString());
        assertEquals("mypack:katana", WeaponItems.shown("mypack:katana", false).asString());
        assertNull(WeaponItems.shown(null, true));
    }
}
