package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.plan.Catalog;
import com.sack.rpgroll.cooking.plan.Effort;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.registry.Fixture;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CookingItemsTest {

    private static Edible edible(String id) {
        return Edible.of(Catalog.get().item(id).orElseThrow(), new Effort(Catalog.get()));
    }

    @Test
    void remainder() {
        assertEquals(ItemRef.parse("minecraft:bowl"), edible("tomato_soup").remainder());
        assertNull(edible("toast").remainder());
    }

    @Test
    void hungerAndSaturation() {
        assertEquals(new Edible(4, 2.4f, false, false, null), edible("toast"));
        assertTrue(edible("coffee").drink());
        assertNull(edible("flour"), "una preparación no se come");
        assertTrue(Edible.of(com.sack.rpgroll.cooking.plan.Bundled.get().item("meat_feast").orElseThrow(), new Effort(Catalog.get())).feast(), "un banquete solo se come servido");
    }

    @Test
    void idComesFromOurTagOnly() {
        assertEquals(Optional.of("flour"), CookingItems.id(Stacks.own("flour", 1)));
        assertEquals(Optional.empty(), CookingItems.id(Stacks.plain(Material.TRIAL_KEY, 1)));
        assertEquals(Optional.empty(), CookingItems.id(null));
    }

    @TempDir
    Path folder;

    /** Lo que decide si dos se apilan: mismo material, marca, modelo, nombre y tamaño de pila. */
    @Test
    void createsWithTagModelAndName() throws Exception {
        ContentRegistry content = Fixture.load(folder, "utensils/u.yml", """
                knife_iron:
                  name: {es: "Cuchillo de hierro", en: "Iron knife"}
                  fallback: IRON_SWORD
                  utensil: knife
                  durability: 250
                """);
        for (boolean pack : new boolean[]{true, false}) {
            Damageable meta = mock(Damageable.class);
            PersistentDataContainer pdc = mock(PersistentDataContainer.class);
            when(meta.getPersistentDataContainer()).thenReturn(pdc);
            CookingItems items = new CookingItems(content, new Effort(content), "en", pack, ref -> Optional.empty(), q -> net.kyori.adventure.text.Component.text(q.name()), java.util.Map.of("knife_iron", 7.5));
            try (MockedConstruction<ItemStack> made = mockConstruction(ItemStack.class, (item, context) -> {
                assertEquals(List.of(Material.TRIAL_KEY, 1), context.arguments());
                when(item.getItemMeta()).thenReturn(meta);
            })) {
                ItemStack knife = items.create("knife_iron", 1).orElseThrow();
                assertSame(made.constructed().getFirst(), knife);
                verify(knife).setItemMeta(meta);
                assertTrue(items.create("nothing", 1).isEmpty());
            }
            verify(pdc).set(new NamespacedKey("rpgroll_cooking", "id"), PersistentDataType.STRING, "knife_iron");
            verify(meta).setItemModel(NamespacedKey.fromString(pack ? "rpgroll_cooking:knife_iron" : "minecraft:iron_sword"));
            verify(meta).setMaxStackSize(1);
            verify(meta).setMaxDamage(250);
            verify(pdc).set(new NamespacedKey("rpgroll", "sell-value"), PersistentDataType.DOUBLE, 7.5);
            ArgumentCaptor<Component> name = ArgumentCaptor.forClass(Component.class);
            verify(meta).itemName(name.capture());
            assertEquals("Iron knife", PlainTextComponentSerializer.plainText().serialize(name.getValue()));
        }
    }

    @Test
    void utensilWearsAndBreaks() {
        ItemStack knife = Stacks.own("knife_iron", 1);
        ItemStack copy = Stacks.own("knife_iron", 1);
        Damageable meta = mock(Damageable.class);
        when(knife.clone()).thenReturn(copy);
        when(copy.getItemMeta()).thenReturn(meta);
        when(meta.hasMaxDamage()).thenReturn(true);
        when(meta.getMaxDamage()).thenReturn(250);

        when(meta.getDamage()).thenReturn(248);
        assertSame(copy, CookingItems.damageUtensil(knife, 1));
        verify(meta).setDamage(249);

        when(meta.getDamage()).thenReturn(249);
        assertNull(CookingItems.damageUtensil(knife, 1));
    }
}
