package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.Quality;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

class QualitiesTest {

    private static ItemStack marked(String key, Object value) {
        ItemStack item = Stacks.plain(Material.EGG, 1);
        PersistentDataContainer data = Stacks.withMeta(item).getPersistentDataContainer();
        if (value instanceof Integer number) {
            when(data.get(NamespacedKey.fromString(key), PersistentDataType.INTEGER)).thenReturn(number);
        } else {
            when(data.get(NamespacedKey.fromString(key), PersistentDataType.STRING)).thenReturn((String) value);
        }
        return item;
    }

    @Test
    void withoutAMarkItIsCommon() {
        assertEquals(Quality.COMMON, Qualities.of(null));
        assertEquals(Quality.COMMON, Qualities.of(Stacks.plain(Material.EGG, 1)));
        ItemStack other = Stacks.plain(Material.EGG, 1);
        Stacks.withMeta(other);
        assertEquals(Quality.COMMON, Qualities.of(other));
    }

    @Test
    void readsOursAndTheOtherModules() {
        Map.of("rpgrollranching:product-quality", List.of("COMMON", "GOOD", "PREMIUM", "ORGANIC", "LEGENDARY"),
                "rpgroll:crafting_quality", List.of("ROUGH", "STANDARD", "FINE", "MASTERWORK", "LEGENDARY"),
                "rpgroll_cooking:quality", List.of(0, 1, 2, 3, 4)).forEach((key, scale) ->
                assertEquals(List.of(Quality.values()), scale.stream().map(v -> Qualities.of(marked(key, v))).toList(), key));
    }

    @Test
    void strangeMarksDoNotBreak() {
        assertEquals(Quality.COMMON, Qualities.of(marked("rpgrollranching:product-quality", "DIVINE")));
        assertEquals(Quality.LEGENDARY, Qualities.of(marked("rpgroll_cooking:quality", 99)));
        assertEquals(Quality.COMMON, Qualities.of(marked("rpgroll_cooking:quality", -3)));
    }

    @Test
    void pointsToQuality() {
        assertEquals(List.of(Quality.COMMON, Quality.COMMON, Quality.GOOD, Quality.GOOD, Quality.EXCELLENT, Quality.GOURMET,
                        Quality.GOURMET, Quality.LEGENDARY, Quality.LEGENDARY),
                Stream.of(-5.0, 29.9, 30.0, 54.9, 55.0, 75.0, 91.9, 92.0, 105.0).map(Quality::of).toList());
    }
}
