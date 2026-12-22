package com.sack.rpgroll.traders.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.FakeItems;
import com.sack.rpgroll.traders.fakes.Stacks;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

class ItemFactoryTest {

    static ItemStackDef def(String ref, int amount) {
        return new ItemStackDef(ItemRef.parse(ref), amount);
    }

    @Test
    void sharesStacksBetweenTimes() {
        List<List<ItemStack>> each = FakeItems.factory().each(List.of(def("bread", 40), def("emerald", 1)), 3).orElseThrow();
        assertEquals(3, each.size());
        assertEquals("BREADx64,EMERALDx3,BREADx56", FakeItems.describe(ItemFactory.merged(each)));
        assertEquals("BREADx64,EMERALDx2,BREADx16", FakeItems.describe(ItemFactory.merged(each.subList(0, 2))));
    }

    /** Una espada con estadísticas al azar: cada unidad sale de una tirada, no copiada de la primera. */
    @Test
    void everyTimeIsCreatedOnItsOwn() {
        int[] made = {0};
        ItemFactory random = new ItemFactory((ref, amount) -> Optional.of(Stacks.rpgItem(Material.IRON_SWORD, "roll" + made[0]++,
                amount)));
        assertEquals(3, ItemFactory.merged(random.each(List.of(def("item:espada", 1)), 3).orElseThrow()).size());
    }

    @Test
    void whatDoesNotExistIsEmpty() {
        assertTrue(FakeItems.factory().each(List.of(def("bread", 1), def("item:nada", 1)), 2).isEmpty());
    }
}
