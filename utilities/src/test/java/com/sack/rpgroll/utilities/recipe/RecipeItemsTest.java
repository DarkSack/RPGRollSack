package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.materials.MaterialItems;
import com.sack.rpgroll.utilities.materials.MaterialsConfig;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecipeItemsTest {
    private final FakeStacks stacks = new FakeStacks();
    /** Los ids pedidos a la fábrica, en orden. */
    private final List<String> calls = new ArrayList<>();
    /** Cuántas llamadas contesta la fábrica antes de quedarse sin ítems. */
    private int available = Integer.MAX_VALUE;
    // Los lectores de PDC son los de verdad: solo las pilas son falsas
    private final MaterialItems materials = new MaterialItems(null,
            new MaterialsConfig(Map.of("gear", 1), List.of(Material.DIRT), List.of()));
    private final UtilitiesItems utilities = new UtilitiesItems(null);
    private final RecipeItems items = new RecipeItems(this::create, materials::idOf,
            i -> utilities.idOf(i).isPresent(), m -> stacks.of(m.name(), 1), stacks);

    private Optional<ItemStack> create(String id) {
        calls.add(id);
        return id.equals("unknown") || calls.size() > available ? Optional.empty()
                : Optional.of(stacks.of("PAPER#" + id, 1));
    }

    /** Una pila con PDC: pares clave, valor. */
    private ItemStack tagged(String kind, Object... tags) {
        ItemStack s = stacks.of(kind, 1);
        ItemMeta meta = mock(ItemMeta.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(s.hasItemMeta()).thenReturn(true);
        when(s.getItemMeta()).thenReturn(meta);
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
        when(s.getPersistentDataContainer()).thenReturn(pdc);
        for (int i = 0; i < tags.length; i += 2) {
            when(pdc.get((NamespacedKey) tags[i], PersistentDataType.STRING)).thenReturn((String) tags[i + 1]);
        }
        return s;
    }

    private List<String> dump(List<ItemStack> list) {
        return list.stream().map(s -> stacks.kind(s) + " x" + s.getAmount()).toList();
    }

    @Test void lookalikesAreNeverIngredients() {
        for (String k : List.of("IRON_INGOT#renamed", "IRON_SWORD#enchanted", "IRON_SWORD#damaged")) {
            assertNull(items.keyOf(tagged(k)), k);
        }
        assertNull(items.keyOf(tagged("IRON_INGOT#other_plugin", new NamespacedKey("other", "id"), "gear")));

        // Las de Utilities son aquí «similares» a la vanilla: solo las frena su PDC
        NamespacedKey device = new NamespacedKey("rpgroll_utilities", "device");
        assertNull(items.keyOf(tagged("WAXED_COPPER_GRATE", UtilitiesItems.ID_KEY, "gen_coal",
                device, "5f0c8f0e-6a57-4d8e-9a43-6f3a1f6f2b11")), "ligado");
        assertNull(items.keyOf(tagged("WAXED_COPPER_GRATE", UtilitiesItems.ID_KEY, "gen_coal")), "sin ligar");
        assertNull(items.keyOf(tagged("PAPER", UtilitiesItems.ID_KEY, "battery_portable")));
        assertNull(items.keyOf(tagged("PAPER", UtilitiesItems.ID_KEY, "energy_meter")));

        assertEquals("IRON_INGOT", items.keyOf(stacks.of("IRON_INGOT", 5)));
        assertEquals("gear", items.keyOf(tagged("PAPER", UtilitiesItems.ID_KEY, "gear")));
        assertEquals("compressed_dirt_x2", items.keyOf(tagged("DIRT", UtilitiesItems.ID_KEY, "compressed_dirt_x2")));
    }

    @Test void nothingIsNotAnIngredient() {
        assertNull(items.keyOf(null));
        assertNull(items.keyOf(stacks.air()));
        assertNull(items.keyOf(stacks.of("IRON_INGOT", 0)));
    }

    @Test void eachOutputIsCreatedSeparately() {
        stacks.max = k -> k.endsWith("battery_portable") ? 1 : k.endsWith("ENDER_PEARL") ? 16 : 64;
        List<ItemStack> batteries = items.outputs(new Part("battery_portable", 3));
        assertEquals(List.of("battery_portable", "battery_portable", "battery_portable"), calls);
        assertEquals(List.of("PAPER#battery_portable x1", "PAPER#battery_portable x1", "PAPER#battery_portable x1"),
                dump(batteries));

        assertEquals(List.of("PAPER#energy_cable_t1 x4"), dump(items.outputs(new Part("energy_cable_t1", 4))));
        assertEquals(List.of("ENDER_PEARL x16", "ENDER_PEARL x16", "ENDER_PEARL x5"),
                dump(items.outputs(new Part("ENDER_PEARL", 37))));
    }

    @Test void outputsAreAllOrNothing() {
        assertEquals(List.of(), items.outputs(new Part("unknown", 1)));
        assertEquals(List.of(), items.outputs(new Part("gear", 0)));
        calls.clear();
        stacks.max = k -> 1;
        available = 2; // la tercera batería no sale: las dos anteriores tampoco cuentan
        assertEquals(List.of(), items.outputs(new Part("battery_portable", 3)));

        RecipeItems empty = new RecipeItems(id -> Optional.of(stacks.air()), materials::idOf, i -> false,
                m -> stacks.air(), stacks);
        assertEquals(List.of(), empty.outputs(new Part("gear", 2)));
    }

    @Test void iconShowsTheAmountOfThePart() {
        assertEquals(List.of("PAPER#gear x3", "IRON_INGOT x9"),
                dump(List.of(items.icon(new Part("gear", 3)), items.icon(new Part("IRON_INGOT", 9)))));
        calls.clear();
        assertTrue(stacks.empty(items.icon(Part.EMPTY)));
        assertEquals(List.of(), calls);
        assertTrue(stacks.empty(items.icon(new Part("unknown", 2))));
    }

    /** Una poción vale por su tipo; con nombre u otra cosa, o de agua, no es ninguna. */
    @Test void potionsHaveTheirOwnKeys() {
        RecipeItems potions = new RecipeItems(this::create, materials::idOf, i -> utilities.idOf(i).isPresent(),
                m -> stacks.of(m.name(), 1), stacks, s -> Optional.of(stacks.kind(s)).filter(k -> k.equals("POTION#long_swiftness"))
                .map(k -> "POTION/long_swiftness"), k -> Optional.of(stacks.of(k.replace('/', '#'), 1)));
        assertEquals("POTION/long_swiftness", potions.keyOf(tagged("POTION#long_swiftness")));
        assertNull(potions.keyOf(tagged("POTION#water")));
        assertNull(items.keyOf(tagged("POTION#long_swiftness"))); // sin las claves, como antes
        stacks.max = k -> 1;
        assertEquals(List.of("SPLASH_POTION#healing x1", "SPLASH_POTION#healing x1"), dump(potions.outputs(new Part("SPLASH_POTION/healing", 2))));
        assertEquals(List.of(), calls); // no pasa por los ítems de Utilities
    }

    @Test void longAndStrongPotionsAreNamedApart() {
        var plain = (net.kyori.adventure.text.TranslatableComponent) PotionKeys.name("SPLASH_POTION/turtle_master");
        assertEquals("item.minecraft.splash_potion.effect.turtle_master", plain.key());
        assertEquals(List.of(), plain.children());
        var longer = (net.kyori.adventure.text.TranslatableComponent) PotionKeys.name("POTION/long_swiftness");
        assertEquals("item.minecraft.potion.effect.swiftness", longer.key());
        assertEquals(List.of(net.kyori.adventure.text.Component.text(" +")), longer.children());
        assertEquals(List.of(net.kyori.adventure.text.Component.text(" II")), PotionKeys.name("POTION/strong_healing").children());
        assertTrue(PotionKeys.create("STONE/healing").isEmpty() && PotionKeys.create("dust_iron").isEmpty());
    }

    /** Un material con otro nombre lleva el mismo id: a mano vale, pero un pedido no puede gastarlo. */
    @Test void aRenamedMaterialIsNotAnExactOne() {
        ItemStack gear = tagged("PAPER#gear", UtilitiesItems.ID_KEY, "gear");
        ItemStack renamed = tagged("PAPER#gear#renamed", UtilitiesItems.ID_KEY, "gear");
        assertEquals("gear", items.keyOf(renamed));
        assertEquals("gear", items.exactKey(gear));
        assertNull(items.exactKey(renamed));
        assertEquals("IRON_INGOT", items.exactKey(tagged("IRON_INGOT")));
        assertNull(items.exactKey(tagged("IRON_INGOT#renamed")));
    }
}
