package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.cooking.plan.Bundled;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FreshnessTest {

    private int today = 100;
    private final LangManager lang = mock(LangManager.class);
    private final Freshness fresh = freshness(true);

    private Freshness freshness(boolean enabled) {
        when(lang.component(any(), any(Object[].class))).thenAnswer(i -> Component.text(i.getArgument(0) + " " + i.getArgument(2)));
        return new Freshness(Bundled.get(), new Freshness.Rules(enabled, 5, 10, 4), () -> today, lang);
    }

    /** Un ítem que recuerda sus datos y su descripción, y se copia con ellos. */
    private static ItemStack item(String id) {
        return item(new HashMap<>(Map.of("id", id)), List.of());
    }

    private static ItemStack item(Map<String, Object> data, List<Component> lines) {
        List<List<Component>> lore = new java.util.ArrayList<>(List.of(lines));
        ItemStack item = mock(ItemStack.class);
        ItemMeta meta = mock(ItemMeta.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(pdc.has(any(), any())).thenAnswer(i -> data.containsKey(i.<org.bukkit.NamespacedKey>getArgument(0).getKey()));
        when(pdc.get(any(), any(PersistentDataType.class))).thenAnswer(i -> data.get(i.<org.bukkit.NamespacedKey>getArgument(0).getKey()));
        doAnswer(i -> data.put(i.<org.bukkit.NamespacedKey>getArgument(0).getKey(), i.getArgument(2))).when(pdc)
                .set(any(), any(PersistentDataType.class), any());
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
        when(meta.lore()).thenAnswer(i -> lore.getFirst().isEmpty() ? null : lore.getFirst());
        doAnswer(i -> lore.set(0, i.getArgument(0))).when(meta).lore(any());
        when(item.hasItemMeta()).thenReturn(true);
        when(item.getItemMeta()).thenReturn(meta);
        when(item.getPersistentDataContainer()).thenReturn(pdc);
        when(item.clone()).thenAnswer(i -> item(new HashMap<>(data), lore.getFirst()));
        return item;
    }

    private static List<String> lore(ItemStack item) {
        return item.getItemMeta().lore().stream().map(l -> ((TextComponent) l).content()).toList();
    }

    private int life(String id) {
        return fresh.life(Bundled.get().item(id).orElseThrow());
    }

    @Test
    void howLongThingsLast() {
        for (String raw : List.of("tomato", "strawberry", "golden_pippin")) {
            assertEquals(5, life(raw), raw);
        }
        for (String cooked : List.of("beef_taco", "coffee", "meat_feast", "garden_salad", "corn_dough", "fresh_cheese", "proofed_dough")) {
            assertEquals(10, life(cooked), cooked);
        }
        for (String always : List.of("rice", "peppercorn", "salt", "flour", "dried_fruit", "bacon", "red_salsa", "oil", "chili_powder", "golden_cider", "cheese", "miner_ration", "loaf", "tomato_seeds",
                "compost", "plate", "spoiled_food", "banquet")) {
            assertEquals(0, life(always), always);
        }
    }

    @Test
    void goesBadOnItsDay() {
        ItemStack taco = fresh.stamp(item("beef_taco"));
        assertEquals(List.of("fresh.until 109"), lore(taco));
        assertEquals(OptionalInt.of(10), fresh.left(taco));
        today = 109;
        assertEquals(OptionalInt.of(1), fresh.left(taco));
        assertFalse(fresh.spoiled(taco));
        today = 110;
        assertTrue(fresh.spoiled(taco));
    }

    /** {@code /time set 0} hace retroceder el día. */
    @Test
    void clockGoingBack() {
        ItemStack taco = fresh.stamp(item("beef_taco"));
        today = 0;
        assertEquals(OptionalInt.of(10), fresh.left(taco));
        assertSame(taco, fresh.chilled(taco));
    }

    @Test
    void undatedAndDurableNeverGoBad() {
        assertEquals(OptionalInt.empty(), fresh.left(item("beef_taco")), "ya existía al encenderla");
        ItemStack salt = item("salt");
        assertSame(salt, fresh.stamp(salt));
        assertEquals(OptionalInt.empty(), fresh.left(null));
    }

    @Test
    void switchedOff() {
        ItemStack old = fresh.stamp(item("beef_taco"));
        today = 500;
        Freshness off = freshness(false);
        ItemStack taco = item("beef_taco");
        assertSame(taco, off.stamp(taco));
        assertFalse(off.spoiled(old), "vuelve a valer");
        assertFalse(Freshness.Rules.read(YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/config.yml"))).enabled());
    }

    /** Doce días en el refrigerador cuentan como tres. */
    @Test
    void fridge() {
        ItemStack pudding = fresh.stamp(item("pudding"));
        today = 112;
        assertTrue(fresh.spoiled(pudding));
        ItemStack out = fresh.chilled(pudding);
        assertEquals(OptionalInt.of(7), fresh.left(out));
        assertEquals(List.of("fresh.until 118"), lore(out), "una fecha, no dos");
    }

    @Test
    void feastKeepsBothLines() {
        ItemStack feast = item("meat_feast");
        feast.getItemMeta().getPersistentDataContainer().set(new org.bukkit.NamespacedKey("rpgroll_cooking", "portions"), PersistentDataType.INTEGER, 8);
        ItemStack started = Feasts.with(fresh.stamp(feast), new Feast(8, 7, Set.of(new UUID(1, 2))), Component.text("quedan 7"));
        assertEquals(List.of("quedan 7", "fresh.until 109"), lore(started));
        ItemStack again = Feasts.with(started, new Feast(8, 6, Set.of(new UUID(1, 2), new UUID(3, 4))), Component.text("quedan 6"));
        assertEquals(List.of("quedan 6", "fresh.until 109"), lore(again));
        assertEquals(new Feast(8, 6, Set.of(new UUID(1, 2), new UUID(3, 4))), Feasts.of(again).orElseThrow());
        assertEquals(OptionalInt.of(10), fresh.left(again));
    }

    @Test
    void nobodyEatsIt() {
        ItemStack taco = fresh.stamp(item("beef_taco"));
        FreshnessListener listener = new FreshnessListener(fresh::left, lang);
        Player player = mock(Player.class);
        PlayerItemConsumeEvent good = new PlayerItemConsumeEvent(player, taco, EquipmentSlot.HAND);
        listener.onConsume(good);
        assertFalse(good.isCancelled());
        today = 110;
        PlayerItemConsumeEvent bad = new PlayerItemConsumeEvent(player, taco, EquipmentSlot.HAND);
        listener.onConsume(bad);
        assertTrue(bad.isCancelled());
        verify(lang).send(player, "fresh.spoiled");
    }
}
