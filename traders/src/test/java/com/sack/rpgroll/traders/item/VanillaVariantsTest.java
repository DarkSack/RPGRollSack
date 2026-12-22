package com.sack.rpgroll.traders.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.traders.model.ItemRef;
import io.papermc.paper.registry.RegistryAccess;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.potion.PotionType;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

class VanillaVariantsTest {

    static {
        // Enchantment pide sus constantes al registro del servidor una sola vez, al cargarse la clase.
        try (MockedStatic<RegistryAccess> access = mockStatic(RegistryAccess.class)) {
            RegistryAccess registries = mock(RegistryAccess.class, i -> mock(Registry.class));
            access.when(RegistryAccess::registryAccess).thenReturn(registries);
            assertNull(Enchantment.SHARPNESS);
        }
    }

    final Enchantment sharpness = mock(Enchantment.class);
    final List<Things.Give> all;
    final ItemMatcher matcher;

    VanillaVariantsTest() {
        when(sharpness.getMaxLevel()).thenReturn(5);
        all = VanillaVariants.all(VanillaVariantsTest::blank, () -> Map.of("sharpness", sharpness));
        matcher = new ItemMatcher(new ItemFactory((ref, amount) -> create(ref.toString())));
    }

    /** Una pila que recuerda su poción y sus encantamientos guardados, y se compara con ellos. */
    static ItemStack blank(Material type) {
        ItemStack s = mock(ItemStack.class);
        ItemMeta meta = type == Material.ENCHANTED_BOOK ? mock(EnchantmentStorageMeta.class) : mock(PotionMeta.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(pdc.isEmpty()).thenReturn(true);
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
        Object[] potion = new Object[1];
        Map<Enchantment, Integer> stored = new HashMap<>();
        if (meta instanceof PotionMeta p) {
            doAnswer(i -> potion[0] = i.getArgument(0)).when(p).setBasePotionType(any());
            when(p.getBasePotionType()).thenAnswer(i -> potion[0]);
        } else if (meta instanceof EnchantmentStorageMeta e) {
            when(e.addStoredEnchant(any(), anyInt(), anyBoolean())).thenAnswer(i -> {
                stored.put(i.getArgument(0), i.getArgument(1));
                return true;
            });
            when(e.getStoredEnchants()).thenReturn(stored);
        }
        when(s.getType()).thenReturn(type);
        when(s.getAmount()).thenReturn(1);
        when(s.hasItemMeta()).thenReturn(true);
        when(s.getItemMeta()).thenReturn(meta);
        when(s.toString()).thenAnswer(i -> type + " " + potion[0] + " " + stored.values() + " " + meta.hasDisplayName());
        when(s.isSimilar(any())).thenAnswer(i -> s.toString().equals(i.getArgument(0).toString()));
        return s;
    }

    Optional<ItemStack> create(String ref) {
        ItemRef r = ItemRef.parse(ref);
        return all.stream().filter(g -> g.type().equals(r.type())).findFirst().orElseThrow().create(r.id());
    }

    @Test
    void potionsAreToldApart() {
        ItemStack healing = create("potion:strong_healing").orElseThrow();
        assertEquals(Material.POTION, healing.getType());
        assertEquals(PotionType.STRONG_HEALING, ((PotionMeta) healing.getItemMeta()).getBasePotionType());
        assertEquals(Material.SPLASH_POTION, create("splash_potion:swiftness").orElseThrow().getType());
        assertEquals(Material.LINGERING_POTION, create("lingering_potion:swiftness").orElseThrow().getType());
        ItemRef ref = ItemRef.parse("potion:strong_healing");
        assertTrue(matcher.matches(create("potion:strong_healing").orElseThrow(), ref));
        assertFalse(matcher.matches(create("potion:healing").orElseThrow(), ref));
        assertFalse(matcher.matches(create("splash_potion:strong_healing").orElseThrow(), ref));
        ItemStack named = create("potion:strong_healing").orElseThrow();
        when(named.getItemMeta().hasDisplayName()).thenReturn(true);
        assertFalse(matcher.matches(named, ref));
    }

    @Test
    void booksCarryOneEnchantment() {
        ItemStack book = create("book:sharpness/5").orElseThrow();
        assertEquals(Material.ENCHANTED_BOOK, book.getType());
        assertEquals(Map.of(sharpness, 5), ((EnchantmentStorageMeta) book.getItemMeta()).getStoredEnchants());
        assertTrue(matcher.matches(create("book:sharpness/5").orElseThrow(), ItemRef.parse("book:sharpness/5")));
        assertFalse(matcher.matches(create("book:sharpness/4").orElseThrow(), ItemRef.parse("book:sharpness/5")));
    }

    @Test
    void whatDoesNotExistIsEmpty() {
        for (String ref : List.of("potion:nada", "potion:strong healing", "book:sharpness/0", "book:sharpness/256",
                "book:sharpness/-1", "book:sharpness/x", "book:sharpness", "book:nada/1", "book:/1")) {
            assertTrue(create(ref).isEmpty(), ref);
        }
    }

    /** Todo lo que se ofrece al escribir se puede crear. */
    @Test
    void everyIdExists() {
        for (Things.Give give : all) {
            assertFalse(give.ids().isEmpty(), give.type());
            give.ids().forEach(id -> assertTrue(give.create(id).isPresent(), give.type() + ":" + id));
        }
    }

    /** Elegir en el editor la poción de la mano no puede dejar «una poción cualquiera». */
    @Test
    void aStackInHandKnowsItsReference() {
        when(sharpness.getKey()).thenReturn(org.bukkit.NamespacedKey.minecraft("sharpness"));
        for (String ref : List.of("potion:strong_healing", "splash_potion:swiftness", "book:sharpness/3")) {
            assertEquals(Optional.of(ItemRef.parse(ref)), ItemMatcher.ref(create(ref).orElseThrow()), ref);
        }
    }
}
