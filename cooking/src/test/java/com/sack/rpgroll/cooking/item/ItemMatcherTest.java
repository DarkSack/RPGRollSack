package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.ItemRef;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ItemMatcherTest {

    private static final ItemRef EGG = ItemRef.parse("minecraft:egg");
    private static final ItemRef KEY = ItemRef.parse("minecraft:trial_key");
    private static final ItemRef TROUT = ItemRef.parse("pez:trout");

    private final ItemStack troutSample = mock(ItemStack.class);
    private final ItemMatcher matcher = new ItemMatcher(Set.of(TROUT, ItemRef.parse("pez:gone")),
            ref -> ref.equals(TROUT) ? Optional.of(troutSample) : Optional.empty(), item -> false);

    @Test
    void plainVanilla() {
        assertTrue(matcher.matches(Stacks.plain(Material.EGG, 1), EGG));
        assertFalse(matcher.matches(Stacks.plain(Material.BEEF, 1), EGG));
        assertFalse(matcher.matches(null, EGG));
    }

    @Test
    void changedVanillaIsNotAnIngredient() {
        ItemStack named = Stacks.plain(Material.EGG, 1);
        when(Stacks.withMeta(named).hasDisplayName()).thenReturn(true);
        assertFalse(matcher.matches(named, EGG));

        ItemStack enchanted = Stacks.plain(Material.EGG, 1);
        when(Stacks.withMeta(enchanted).hasEnchants()).thenReturn(true);
        assertFalse(matcher.matches(enchanted, EGG));

        ItemStack foreign = Stacks.plain(Material.EGG, 1);
        when(Stacks.withMeta(foreign).getPersistentDataContainer().isEmpty()).thenReturn(false);
        assertFalse(matcher.matches(foreign, EGG));
    }

    /** Un huevo de misión marcado solo con lore, o una poción que no es agua: no son iguales a uno recién hecho. */
    @Test
    void anyDifferenceFromAFreshOneCounts() {
        ItemStack fresh = mock(ItemStack.class);
        ItemMatcher vanilla = new ItemMatcher(Set.of(), ref -> Optional.of(fresh), item -> false);
        ItemStack lore = Stacks.plain(Material.EGG, 1);
        Stacks.withMeta(lore);
        assertFalse(vanilla.matches(lore, EGG));
        ItemStack water = Stacks.plain(Material.POTION, 1);
        Stacks.withMeta(water);
        when(fresh.isSimilar(water)).thenReturn(true);
        assertTrue(vanilla.matches(water, ItemRef.parse("minecraft:potion")));
    }

    @Test
    void ownItemsGoByTheirId() {
        assertTrue(matcher.matches(Stacks.own("flour", 1), ItemRef.own("flour")));
        assertFalse(matcher.matches(Stacks.own("flour", 1), ItemRef.own("salt")));
        assertFalse(matcher.matches(Stacks.own("flour", 1), KEY), "una harina no es una llave");
        assertFalse(matcher.matches(Stacks.plain(Material.TRIAL_KEY, 1), ItemRef.own("flour")));
    }

    @Test
    void otherModulesGoBySample() {
        ItemStack trout = Stacks.plain(Material.COD, 1);
        Stacks.withMeta(trout);
        when(troutSample.isSimilar(trout)).thenReturn(true);
        assertTrue(matcher.matches(trout, TROUT));
        assertFalse(matcher.matches(Stacks.plain(Material.COD, 1), TROUT));
        assertFalse(matcher.matches(trout, ItemRef.parse("pez:gone")));
    }

    @Test
    void countsTheInventory() {
        ItemStack trout = Stacks.plain(Material.COD, 2);
        when(Stacks.withMeta(trout).hasDisplayName()).thenReturn(true);
        when(troutSample.isSimilar(trout)).thenReturn(true);
        PlayerInventory inventory = mock(PlayerInventory.class);
        ItemStack[] contents = {Stacks.plain(Material.EGG, 3), null, Stacks.own("flour", 5), Stacks.plain(Material.EGG, 16), trout};
        when(inventory.getStorageContents()).thenReturn(contents);
        assertEquals(Map.of(EGG, 19, ItemRef.own("flour"), 5, TROUT, 2), matcher.count(inventory));
    }

    /** Un banquete festivo empezado no vale para el legendario. */
    @Test
    void startedFeastIsNotAnIngredient() {
        ItemStack whole = Stacks.own("festive_feast", 1);
        org.bukkit.persistence.PersistentDataContainer data = (org.bukkit.persistence.PersistentDataContainer) whole.getPersistentDataContainer();
        when(data.get(new org.bukkit.NamespacedKey("rpgroll_cooking", "portions"), org.bukkit.persistence.PersistentDataType.INTEGER)).thenReturn(10);
        ItemMatcher matcher = new ItemMatcher(java.util.List.of(), ref -> java.util.Optional.empty(), item -> false);
        assertTrue(matcher.matches(whole, ItemRef.own("festive_feast")));
        when(data.get(new org.bukkit.NamespacedKey("rpgroll_cooking", "portions_left"), org.bukkit.persistence.PersistentDataType.INTEGER)).thenReturn(9);
        assertFalse(matcher.matches(whole, ItemRef.own("festive_feast")));
    }

    /** Lo pasado solo vale de compost, pero lo que ya se encargó sigue siendo lo que era. */
    @Test
    void spoiledFood() {
        ItemStack tomato = Stacks.own("tomato", 1);
        ItemMatcher matcher = new ItemMatcher(java.util.List.of(), ref -> Optional.empty(), item -> true);
        assertEquals(Optional.of(ItemRef.own("spoiled_food")), matcher.ref(tomato));
        assertEquals(Optional.of(ItemRef.own("tomato")), matcher.paid(tomato));
        assertTrue(com.sack.rpgroll.cooking.plan.Bundled.get().recipe("compost").orElseThrow().parts().getFirst().options().contains(ItemMatcher.SPOILED));
    }

    /** Lo de un animal de Ranching lleva marca, calidad y lore, y sigue siendo leche, huevo o carne. */
    @Test
    void ranchProductsCountAsTheirMaterial() {
        ItemStack egg = Stacks.plain(Material.EGG, 3);
        org.bukkit.persistence.PersistentDataContainer data = Stacks.withMeta(egg).getPersistentDataContainer();
        when(data.isEmpty()).thenReturn(false);
        when(data.has(new org.bukkit.NamespacedKey("rpgrollranching", "product-type"), org.bukkit.persistence.PersistentDataType.STRING))
                .thenReturn(true);
        assertTrue(matcher.matches(egg, EGG));
        assertFalse(matcher.matches(egg, TROUT));
    }
}
