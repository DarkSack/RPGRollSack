package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.registry.Fixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FoodEffectTest {

    @Test
    void bundled() {
        ContentRegistry content = Bundled.get();
        assertEquals(List.of(), content.problems());
        List<CookItem> dishes = content.items().stream().filter(i -> i.kind().edible()).toList();
        assertEquals(76, dishes.size());
        assertEquals(content.effects().stream().map(FoodEffect::id).collect(Collectors.toSet()),
                dishes.stream().map(CookItem::effect).collect(Collectors.toSet()));
        assertEquals(25, content.effects().size());
        for (FoodEffect effect : content.effects()) {
            assertEquals(Set.of("es", "en", "pt_BR"), effect.names().keySet(), effect.id());
            assertEquals(Set.of("es", "en", "pt_BR"), effect.about().keySet(), effect.id());
        }
        FoodEffect spicy = content.effect("spicy").orElseThrow();
        assertEquals(900, spicy.ticks());
        assertEquals(Map.of("fire_resistance", 1), spicy.potions());
        FoodEffect fresh = content.effect("refreshed").orElseThrow();
        assertEquals(0.9, fresh.exhaustion());
        assertEquals(20, fresh.stamina());
        assertTrue(content.effect("cozy").orElseThrow().freezeProof());
    }

    @Test
    void badOnesAreSkipped(@TempDir Path folder) throws IOException {
        Fixture.write(folder, "effects.yml", """
                good: {seconds: 10, attributes: {movement_speed: 0.1}}
                unknown_attribute: {seconds: 10, attributes: {max_health: 0.1}}
                too_much: {seconds: 10, attributes: {movement_speed: 0.9}}
                potion: {seconds: 10, potions: {alegria: 1}}
                level: {seconds: 10, potions: {speed: 0}}
                no_time: {seconds: 0}
                tiring: {seconds: 10, exhaustion: 0}
                """);
        ContentRegistry c = Fixture.load(folder, "foods/a.yml", """
                a:
                  effect: too_much
                  recipe: {station: pan, ingredients: [{item: "minecraft:egg"}], duration_ticks: 20}
                b:
                  effect: good
                  recipe: {station: pan, ingredients: [{item: "minecraft:egg"}], duration_ticks: 20}
                """);
        assertEquals(List.of("good"), c.effects().stream().map(FoodEffect::id).toList());
        assertEquals(List.of("unknown_attribute", "too_much", "potion", "level", "no_time", "tiring"), c.problems().stream()
                .filter(p -> p.key().equals("effect_value")).map(p -> p.where()).toList());
        assertEquals(List.of("a"), c.problems().stream().filter(p -> p.key().equals("effect")).map(p -> p.where()).toList());
        assertNull(c.item("a").orElseThrow().effect(), "el plato sigue, sin efecto");
        assertEquals("good", c.item("b").orElseThrow().effect());
    }
}
