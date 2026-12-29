package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.chef.ChefRules;
import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Specialty;
import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.sack.rpgroll.cooking.model.ItemRef.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChefMenusTest {

    private static final ChefRules RULES = ChefRules.read(new org.bukkit.configuration.file.YamlConfiguration());

    private static ItemStack stack(String id, int amount) {
        return Live.stack(id.startsWith("mc:") ? ItemRef.parse("minecraft:" + id.substring(3)) : own(id), amount);
    }

    /** Con eso en la mano principal, que es el primer hueco. */
    private static Screen holding(ItemStack held, ItemStack... carried) {
        ItemStack[] all = new ItemStack[carried.length + 1];
        all[0] = held;
        System.arraycopy(carried, 0, all, 1, carried.length);
        Screen s = new Screen(all);
        when(s.bag.getItemInMainHand()).thenAnswer(i -> s.bag.getItem(0));
        when(s.bag.getHeldItemSlot()).thenReturn(0);
        doAnswer(i -> {
            s.bag.setItem(0, i.getArgument(0));
            return null;
        }).when(s.bag).setItemInMainHand(any());
        return s;
    }

    @Test
    void theProfileShowsLevelBarAndGoesAround() {
        Screen s = new Screen();
        s.chef.xp = RULES.total(7) + 61;
        s.open(() -> new HubMenu(s.player, s.services));
        s.click(HubMenu.PROFILE);
        assertTrue(s.at(ProfileMenu.LEVEL).contains("chef.level [level, 7]"), s.at(0));
        assertTrue(s.at(ProfileMenu.LEVEL).contains("chef.xp [xp, 61, next, 122]"), s.at(0));
        assertEquals(3, s.between(ProfileMenu.BAR, ProfileMenu.BAR + 5).stream().filter(i -> i.startsWith("YELLOW")).count());
        s.click(ProfileMenu.MASTERY);
        assertInstanceOf(MasteryMenu.class, s.current());
        s.click(PagedMenu.BACK);
        s.click(ProfileMenu.CHALLENGES);
        assertEquals(12, s.between(0, 26).size());
        s.click(ChallengesMenu.BACK);
        s.click(ProfileMenu.SPECIALTY);
        s.click(SpecialtyMenu.BACK);
        s.click(ProfileMenu.BACK);
        assertInstanceOf(HubMenu.class, s.current());
    }

    @Test
    void masteryGoesFromMostToLeast() {
        Screen s = new Screen();
        s.chef.dishes.put("toast", new com.sack.rpgroll.cooking.chef.Chef.Dish(3, 1));
        s.chef.dishes.put("flour", new com.sack.rpgroll.cooking.chef.Chef.Dish(16, 2));
        s.chef.dishes.put("gone_dish", new com.sack.rpgroll.cooking.chef.Chef.Dish(90, 0));
        s.open(() -> new MasteryMenu(s.player, s.services));
        assertEquals(2, s.between(0, 44).size());
        assertTrue(s.at(0).contains("flour") && s.at(0).contains("★★☆☆☆") && s.at(0).contains("chef.next_rank [count, 40]"), s.at(0));
        assertTrue(s.at(1).contains("toast"), s.at(1));
    }

    @Test
    void theSpecialtyAsksTwiceAndNeedsTheLevel() {
        Screen s = new Screen();
        s.open(() -> new SpecialtyMenu(s.player, s.services));
        s.click(SpecialtyMenu.SLOTS.get(1));
        s.click(SpecialtyMenu.SLOTS.get(1));
        assertNull(s.chef.specialty, "sin nivel no se elige");
        s.chef.xp = RULES.total(15);
        s.click(SpecialtyMenu.SLOTS.get(1));
        assertNull(s.chef.specialty);
        assertTrue(s.at(SpecialtyMenu.SLOTS.get(1)).contains("chef.confirm"), s.at(11));
        s.click(SpecialtyMenu.SLOTS.get(2));
        assertNull(s.chef.specialty, "otra distinta vuelve a preguntar");
        s.click(SpecialtyMenu.SLOTS.get(2));
        assertEquals(Specialty.STEWS, s.chef.specialty);
    }

    @Test
    void aLockedDishSaysHowToLearnItAndCannotBeOrdered() {
        Screen s = new Screen(stack("chocolate", 4), stack("bun", 1), stack("beef_patty", 1), stack("cheese", 1), stack("lettuce", 1),
                stack("mayonnaise", 1), stack("plate", 1));
        s.progression.set("locks", true);
        s.openStation(StationKind.PREP);
        int slot = s.slotOf("burger");
        assertTrue(s.at(slot).contains("chef.need_dish [dish, Filete asado]"), s.at(slot));
        s.click(slot);
        assertInstanceOf(RecipeMenu.class, s.current());
        assertTrue(s.at(RecipeMenu.DISH).contains("chef.locked"), s.at(RecipeMenu.DISH));
        s.tried.add("burger");
        s.openStation(StationKind.PREP);
        s.click(s.slotOf("burger"));
        assertInstanceOf(AmountMenu.class, s.current());
    }

    @Test
    void qualitySaysWhereItComesFrom() {
        Screen s = new Screen(stack("mc:wheat", 8));
        s.chef.xp = RULES.total(50);
        s.chef.dishes.put("flour", new com.sack.rpgroll.cooking.chef.Chef.Dish(200, 0));
        s.openStation(StationKind.MILL);
        s.click(s.slotOf("flour"));
        assertTrue(s.at(AmountMenu.DISH).contains("quality.expected"), s.at(AmountMenu.DISH));
        s.click(AmountMenu.QUALITY);
        assertTrue(s.at(QualityMenu.INGREDIENTS).contains("quality.points [points, 9, most, 45]"), s.at(QualityMenu.INGREDIENTS));
        assertTrue(s.at(QualityMenu.LEVEL).contains("[points, 25, most, 25]"), s.at(QualityMenu.LEVEL));
        assertTrue(s.at(QualityMenu.TOOL).contains("[points, 9, most, 15]") && s.at(QualityMenu.TOOL).contains("quality.no_tool"), s.at(QualityMenu.TOOL));
        assertTrue(s.at(QualityMenu.MASTERY).contains("[points, 15, most, 15]"), s.at(QualityMenu.MASTERY));
        assertEquals(8, s.bag.getItem(0).getAmount(), "mirar no gasta");
        s.click(QualityMenu.BACK);
        assertInstanceOf(AmountMenu.class, s.current());
    }

    @Test
    void theMortarGrindsAtOnce() {
        Screen s = holding(stack("portable_mortar", 1), stack("mc:calcite", 2));
        s.open(() -> new MortarMenu(s.player, s.services));
        s.click(s.slotOf("lime_powder"));
        s.click(s.slotOf("lime_powder"));
        assertEquals(Map.of(own("lime_powder"), 8, own("portable_mortar"), 1), Live.count(s.bag.getStorageContents()));
        assertEquals(2, s.chef.dish("lime_powder").cooked());
        s.click(s.slotOf("lime_powder"));
        assertInstanceOf(RecipeMenu.class, s.current(), "sin calcita, enseña la receta");
    }

    @Test
    void withoutTheMortarInHandNothingIsGround() {
        Screen s = holding(stack("portable_mortar", 1), stack("mc:calcite", 2));
        s.open(() -> new MortarMenu(s.player, s.services));
        s.bag.setItem(0, null);
        s.click(s.slotOf("lime_powder"));
        assertEquals(Map.of(ItemRef.parse("minecraft:calcite"), 2), Live.count(s.bag.getStorageContents()));
        assertNull(s.current());
    }

    @Test
    void theBagKeepsFoodAndGivesItBack() {
        Screen s = holding(bag(), stack("flour", 40), stack("flour", 40), stack("mc:stick", 3), stack("mc:beef", 5));
        s.open(() -> new BagMenu(s.player, s.services));
        s.clickBag(1, ClickType.LEFT);
        s.clickBag(2, ClickType.LEFT);
        assertEquals(List.of("64 flour", "16 flour"), s.between(BagMenu.INSIDE, BagMenu.INSIDE + 8));
        s.clickBag(3, ClickType.LEFT);
        verify(s.lang).send(s.player, "bag.only_food");
        s.clickBag(0, ClickType.LEFT);
        assertTrue(s.bag.getItem(0) != null, "la bolsa no entra en sí misma");
        s.clickBag(4, ClickType.LEFT);
        assertEquals("5 beef", s.at(BagMenu.INSIDE + 2));
        s.click(BagMenu.INSIDE);
        assertEquals(List.of("16 flour", "5 beef"), s.between(BagMenu.INSIDE, BagMenu.INSIDE + 8));
        assertEquals(64, Live.count(s.bag.getStorageContents()).get(own("flour")));
    }

    @Test
    void aFullBagTakesNoMore() {
        ItemStack[] stacks = new ItemStack[10];
        java.util.Arrays.setAll(stacks, i -> stack("flour", 64));
        Screen s = holding(bag(), stacks);
        s.open(() -> new BagMenu(s.player, s.services));
        for (int i = 1; i <= 10; i++) {
            s.clickBag(i, ClickType.LEFT);
        }
        assertEquals(9, s.between(BagMenu.INSIDE, BagMenu.INSIDE + 8).size());
        assertEquals(64, s.bag.getItem(10).getAmount());
        verify(s.lang).send(s.player, "bag.full");
    }

    /** Si ya no la lleva en la mano, no se puede sacar nada de lo que se veía. */
    @Test
    void droppingTheBagClosesIt() {
        Screen s = holding(bag(), stack("flour", 40));
        s.open(() -> new BagMenu(s.player, s.services));
        s.clickBag(1, ClickType.LEFT);
        s.bag.setItem(0, null);
        s.click(BagMenu.INSIDE);
        assertNull(s.current());
        assertFalse(Live.count(s.bag.getStorageContents()).containsKey(own("flour")));
    }

    /** Una bolsa simulada que recuerda sus bytes. */
    private static ItemStack bag() {
        return bag(new byte[1][]);
    }

    private static ItemStack bag(byte[][] inside) {
        ItemStack bag = stack("ingredient_bag", 1);
        org.bukkit.persistence.PersistentDataContainer pdc = bag.getItemMeta().getPersistentDataContainer();
        org.bukkit.NamespacedKey key = new org.bukkit.NamespacedKey("rpgroll_cooking", "inside");
        when(pdc.get(key, org.bukkit.persistence.PersistentDataType.BYTE_ARRAY)).thenAnswer(i -> inside[0]);
        doAnswer(i -> inside[0] = i.getArgument(2)).when(pdc).set(org.mockito.ArgumentMatchers.eq(key), any(), any(byte[].class));
        doAnswer(i -> inside[0] = null).when(pdc).remove(key);
        when(bag.clone()).thenAnswer(i -> bag(new byte[][]{inside[0]}));
        return bag;
    }
}
