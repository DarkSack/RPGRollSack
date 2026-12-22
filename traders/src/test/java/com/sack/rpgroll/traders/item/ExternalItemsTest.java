package com.sack.rpgroll.traders.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.model.ItemRef;

import dev.lone.itemsadder.api.CustomStack;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Sin los plugins de verdad (son de pago): que se les llama como dice su API y que un fallo suyo no rompe nada. Las
 * clases de Oraxen y Nexo no se pueden simular: no cargan sin el plugin en marcha.
 */
class ExternalItemsTest {

    final ItemStack ruby = Stacks.renamed(Material.PAPER, 1);
    final ItemMatcher matcher = new ItemMatcher(new ItemFactory((ref, amount) -> Optional.empty()));

    /** Un plugin con un solo ítem, {@code Mina:Rubi}, sobre papel. */
    final ExternalItems mine = new ExternalItems("itemsadder", () -> List.of("Mina:Rubi"),
            id -> id.equals("Mina:Rubi") ? ruby : null, s -> s == ruby ? "Mina:Rubi" : null);

    ExternalItemsTest() {
        when(ruby.clone()).thenReturn(ruby); // así se puede comparar
    }

    @AfterEach
    void nobodyElseSeesThem() {
        ExternalItems.install(List.of());
    }

    @Test
    void theIdMayHaveAColonAndCapitals() {
        ItemRef ref = ItemRef.parse("itemsadder:mina:rubi");
        assertEquals(new ItemRef("itemsadder", "mina:rubi"), ref);
        assertEquals(List.of("mina:rubi"), List.copyOf(mine.ids()));
        assertEquals(Optional.of(ruby), mine.create("mina:rubi"));
        assertEquals(Optional.empty(), mine.create("mina:borrado"));
    }

    @Test
    void itPaysByItsIdAndNeverAsTheItemItIsMadeOf() {
        ExternalItems.install(List.of(mine));
        assertTrue(matcher.matches(ruby, ItemRef.parse("itemsadder:mina:rubi")));
        assertFalse(matcher.matches(ruby, ItemRef.parse("itemsadder:mina:zafiro")));
        assertFalse(matcher.matches(ruby, ItemRef.parse("oraxen:mina:rubi")));
        assertFalse(matcher.matches(ruby, ItemRef.parse("paper")));
        assertFalse(matcher.matches(Stacks.plain(Material.PAPER, 1), ItemRef.parse("itemsadder:mina:rubi")));
        assertEquals(Optional.of(ItemRef.parse("itemsadder:mina:rubi")), ItemMatcher.ref(ruby));
    }

    @Test
    void anErrorOfTheOtherPluginIsNotHavingIt() {
        ExternalItems broken = new ExternalItems("nexo", () -> {
            throw new IllegalStateException("cargando");
        }, id -> {
            throw new NoSuchMethodError("otra versión");
        }, s -> {
            throw new IllegalStateException("cargando");
        });
        ExternalItems.install(List.of(broken));
        assertEquals(List.of(), List.copyOf(broken.ids()));
        assertEquals(Optional.empty(), broken.create("rubi"));
        assertFalse(matcher.matches(ruby, ItemRef.parse("nexo:rubi")));
        assertEquals(Optional.empty(), ItemMatcher.ref(ruby));
    }

    @Test
    void whatItCreatesIsACopy() {
        ItemStack one = Stacks.plain(Material.PAPER, 1);
        ItemStack copy = Stacks.plain(Material.PAPER, 1);
        when(one.clone()).thenReturn(copy);
        assertEquals(Optional.of(copy), new ExternalItems("nexo", () -> List.of("a"), id -> one, s -> null).create("a"));
    }

    @Test
    void itemsAdder() {
        CustomStack custom = mock(CustomStack.class);
        when(custom.getItemStack()).thenReturn(ruby);
        when(custom.getNamespacedID()).thenReturn("mina:rubi");
        try (var api = mockStatic(CustomStack.class)) {
            api.when(CustomStack::getNamespacedIdsInRegistry).thenReturn(Set.of("mina:rubi"));
            api.when(() -> CustomStack.getInstance("mina:rubi")).thenReturn(custom);
            api.when(() -> CustomStack.byItemStack(ruby)).thenReturn(custom);
            ExternalItems items = ItemsAdderBridge.open();
            assertEquals("itemsadder", items.type());
            assertEquals(List.of("mina:rubi"), List.copyOf(items.ids()));
            assertEquals(Optional.of(ruby), items.create("mina:rubi"));
            assertEquals(Optional.of("mina:rubi"), items.idOf(ruby));
            assertEquals(Optional.empty(), items.idOf(Stacks.plain(Material.PAPER, 1)));
        }
    }

    /** Sus clases no arrancan sin su plugin en marcha: es el mismo fallo que daría una versión que no encaja. */
    @Test
    void oraxenAndNexoWithoutTheirPluginHaveNothing() {
        for (ExternalItems items : List.of(OraxenBridge.open(), NexoBridge.open(), OraxenBridge.open())) {
            assertEquals(List.of(), List.copyOf(items.ids()), items.type());
            assertEquals(Optional.empty(), items.create("rubi"), items.type());
            assertEquals(Optional.empty(), items.idOf(ruby), items.type());
        }
        assertEquals("oraxen", OraxenBridge.open().type());
        assertEquals("nexo", NexoBridge.open().type());
    }
}
