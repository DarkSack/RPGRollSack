package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.cooking.nutrition.NutritionRules.Level;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

class NutritionServiceTest {

    private final Diner d = new Diner();

    private static Nutrients all(double value) {
        return Nutrients.all(value);
    }

    @Test
    void eating() {
        d.eat("beef_taco");
        assertTrue(d.profile().bars.get(Nutrient.PROTEIN) > 30);
        assertEquals(List.of("beef_taco"), d.profile().recent);
        assertEquals(new Profile.Active("spicy", 900), d.profile().food);
        assertEquals(List.of("+fire_resistance1@900"), d.potions);
        Profile written = ProfileCodec.read((byte[]) d.saved.values().iterator().next());
        assertEquals(d.profile().bars, written.bars);
        assertEquals(d.profile().tried, written.tried);
    }

    @Test
    void vanillaFoodFeedsButIsNotADish() {
        d.eat("mc:apple");
        assertEquals(38, d.profile().bars.get(Nutrient.FRUIT), 1e-9);
        assertEquals(List.of(), d.profile().recent);
        assertNull(d.profile().food);
        d.eat("mc:stone");
        assertEquals(38, d.profile().bars.get(Nutrient.FRUIT), 1e-9);
    }

    @Test
    void oneEffectPerGroup() {
        d.eat("grilled_steak");
        assertEquals(Map.of("effect_food/attack_damage", 0.05), d.modifiers);
        d.eat("cookies");
        assertEquals(Map.of("effect_food/movement_speed", 0.06), d.modifiers);
        d.eat("lemonade");
        assertEquals("sweet", d.profile().food.effect());
        assertEquals("refreshed", d.profile().drink.effect());
        d.eat("beef_taco", "cookies");
        assertEquals(List.of("+fire_resistance1@900", "-fire_resistance"), d.potions);
        d.eat("hot_chocolate");
        assertEquals(Map.of("effect_food/movement_speed", 0.06, "effect_drink/movement_speed", 0.04), d.modifiers);
        d.seconds(120);
        assertNull(d.profile().food);
        assertEquals(Map.of("effect_drink/movement_speed", 0.04), d.modifiers);
        d.seconds(120);
        assertEquals(Map.of(), d.modifiers);
    }

    /** Al acabarse solo, Minecraft ya quita su poción. */
    @Test
    void potionEndsByItself() {
        d.eat("beef_taco");
        d.seconds(45);
        assertEquals(List.of("+fire_resistance1@900"), d.potions);
    }

    /** Un cuarto más con tres a la mesa. */
    @Test
    void companyMakesFeastsLast() {
        ItemStack feast = Diner.item("meat_feast");
        d.service.eat(d.player, feast);
        int alone = d.profile().food.ticksLeft();
        d.service.eat(d.player, Diner.shared(feast));
        assertEquals(alone * 5 / 4, d.profile().food.ticksLeft());
    }

    @Test
    void varietyMakesEffectsLast() {
        d.taste(8);
        d.eat("cookies");
        assertEquals(2640, d.profile().food.ticksLeft());
    }

    @Test
    void levels() {
        d.profile().bars = all(50);
        d.seconds(1);
        assertEquals(Level.BALANCED, d.service.view(d.player).level());
        assertEquals(0.9, d.service.exhaustion(d.player), 1e-9);
        assertEquals(1.15, d.service.regeneration(d.player), 1e-9);
        assertEquals(Map.of(), d.modifiers);
        d.profile().bars = all(80);
        d.seconds(1);
        assertEquals(Map.of("nutrition_level/mining_speed", 0.05, "nutrition_level/attack_speed", 0.05), d.modifiers);
        d.profile().bars = all(0);
        d.seconds(1);
        assertEquals(Map.of(), d.modifiers, "sin castigos de fábrica");
        assertEquals(1, d.service.exhaustion(d.player), 1e-9);
        assertEquals(1, d.service.regeneration(d.player), 1e-9);
    }

    @Test
    void exhaustionAddsUp() {
        d.profile().bars = all(50);
        d.seconds(1);
        d.eat("tomato_soup", "lemonade");
        assertEquals(0.9 * 0.95 * 0.9, d.service.exhaustion(d.player), 1e-9);
    }

    @Test
    void penalties(@TempDir Path folder) throws IOException {
        d.content = changed(folder, "nutrition.yml", "penalties: false", "penalties: true");
        d.profile().bars = all(10);
        d.service.reload();
        assertEquals(Map.of("nutrition_level/mining_speed", -0.05, "nutrition_level/attack_speed", -0.05), d.modifiers);
    }

    /** Entrar, recargar y reaparecer muchas veces no suma nada dos veces, ni escribe atributos sin motivo. */
    @Test
    void applyTwiceIsOnce() {
        d.taste(10);
        d.eat("cookies");
        Map<String, Double> once = Map.copyOf(d.modifiers);
        assertEquals(1.0, once.get("discoveries/max_health"));
        for (int i = 0; i < 10; i++) {
            d.rejoin();
            d.service.reload();
            d.service.respawned(d.player);
        }
        assertEquals(once, d.modifiers);
        int writes = d.writes;
        d.seconds(10);
        assertEquals(writes, d.writes);
    }

    @Test
    void healthSurvivesRejoin() {
        d.taste(25);
        assertEquals(22, new DinerMax(d).max());
        d.health = 22;
        d.rejoin();
        assertEquals(22, d.health);
        d.health = 5;
        d.rejoin();
        assertEquals(5, d.health);
        d.health = 21;
        d.service.quit(d.player);
        d.modifiers.clear();
        d.health = 12; // otro plugin se la cambió mientras tanto
        d.start();
        d.service.join(d.player);
        assertEquals(12, d.health);
        d.health = 22;
        d.service.quit(d.player);
        d.modifiers.clear();
        d.health = 20;
        d.content = com.sack.rpgroll.cooking.plan.Catalog.get(); // allí ningún plato cambia, pero la colección sigue
        d.start();
        d.service.join(d.player);
        assertEquals(22, d.health);
    }

    @Test
    void theDeadDoNotComeBackHealed() {
        d.taste(25);
        d.health = 0;
        d.service.died(d.player);
        d.service.quit(d.player);
        d.modifiers.clear();
        d.health = 20;
        d.start();
        d.service.join(d.player);
        assertEquals(20, d.health);
    }

    @Test
    void milkAndDeathEndTheEffects() {
        d.eat("grilled_steak", "hot_chocolate");
        Nutrients before = d.profile().bars;
        d.eat("mc:milk_bucket");
        assertNull(d.profile().food);
        assertNull(d.profile().drink);
        assertEquals(Map.of(), d.modifiers);
        assertEquals(before.get(Nutrient.FAT), d.profile().bars.get(Nutrient.FAT));
        d.eat("grilled_steak");
        d.service.died(d.player);
        assertNull(d.profile().food);
        assertEquals(Map.of(), d.modifiers);
        assertEquals(2, d.profile().tried.size());
    }

    @Test
    void withExtras() {
        d.extras = new Diner.Extras();
        d.rejoin();
        d.eat("lemonade");
        assertEquals(40, d.extras.thirst);
        assertEquals(20, d.extras.stamina);
        assertEquals(30, d.profile().bars.get(Nutrient.HYDRATION), "la barra propia no se usa");
        assertEquals(40, d.service.view(d.player).hydration());
        d.eat("mc:potion");
        assertEquals(40, d.extras.thirst, "la botella de agua ya la suma Extras");
    }

    /** Con la sed de Extras apagada, la hidratación es la nuestra y la stamina sigue siendo suya. */
    @Test
    void staminaWithoutThirst() {
        d.extras = new Diner.Extras();
        d.extras.on = false;
        d.extras.refresh();
        d.rejoin();
        d.eat("lemonade");
        assertEquals(20, d.extras.stamina);
        assertEquals(10, d.extras.thirst);
        assertEquals(60, d.profile().bars.get(Nutrient.HYDRATION), 1e-9);
        assertTrue(d.service.view(d.player).ownHydration());
    }

    @Test
    void thirstSwitchedOn() {
        d.extras = new Diner.Extras();
        d.extras.on = false;
        d.extras.refresh();
        d.rejoin();
        d.eat("lemonade");
        d.extras.on = true;
        assertTrue(d.service.view(d.player).ownHydration(), "hasta recargar, nada cambia");
        d.service.reload();
        assertFalse(d.service.view(d.player).ownHydration());
        d.eat("lemonade");
        assertEquals(40, d.extras.thirst);
        d.service.spend(d.player, 40);
        d.extras.on = false;
        d.service.reload();
        assertEquals(60, d.service.view(d.player).hydration(), 1e-9, "su barra sigue donde la dejó");
    }

    /** Los avisos y la colección cuentan lo mismo: solo platos que siguen existiendo. */
    @Test
    void countsLikeTheMenu() {
        d.profile().tried.add("plato_borrado");
        d.eat("cake");
        verify(d.lang).component("nutrition.first", "dish", "Pastel", "count", 1L);
    }

    @Test
    void withoutExtras() {
        d.eat("lemonade");
        assertEquals(60, d.profile().bars.get(Nutrient.HYDRATION), 1e-9);
        d.eat("mc:potion");
        assertEquals(90, d.service.view(d.player).hydration(), 1e-9);
    }

    @Test
    void failureKeepsTheMeal() {
        d.extras = new Diner.Extras();
        d.extras.broken = true;
        d.rejoin();
        d.eat("lemonade", "lemonade");
        assertEquals(List.of("lemonade", "lemonade"), d.profile().recent);
        assertEquals("refreshed", d.profile().drink.effect());
        assertEquals(40, d.extras.stamina, "lo demás sigue");
    }

    @Test
    void spending() {
        d.service.spend(d.player, 8);
        assertEquals(29, d.profile().bars.get(Nutrient.CARBS), 1e-9);
        d.seconds(60);
        assertEquals(29, ProfileCodec.read((byte[]) d.saved.values().iterator().next()).bars.get(Nutrient.CARBS), 1e-9);
    }

    @Test
    void lockedProfileIsLeftAlone() {
        d.eat("lemonade");
        byte[] newer = {9, 9, 9};
        d.service.quit(d.player);
        d.saved.replaceAll((k, v) -> newer);
        d.modifiers.clear();
        d.start();
        d.service.join(d.player);
        d.eat("grilled_steak");
        d.service.spend(d.player, 40);
        d.seconds(120);
        d.service.quit(d.player);
        assertEquals(Map.of(), d.modifiers);
        assertEquals(newer, d.saved.values().iterator().next());
    }

    @Test
    void resetIsTheWayOut() {
        d.taste(10);
        d.service.reset(d.player);
        assertEquals(Map.of(), d.modifiers);
        assertEquals(0, d.profile().tried.size());
        assertEquals(30, d.profile().bars.get(Nutrient.FAT));
        d.service.quit(d.player);
        assertEquals(0, ProfileCodec.read((byte[]) d.saved.values().iterator().next()).tried.size());
    }

    /** Un efecto borrado del YAML deja de hacer efecto al recargar. */
    @Test
    void effectRemovedWhileActive(@TempDir Path folder) throws IOException {
        d.eat("beef_taco", "hot_chocolate");
        d.content = changed(folder, "effects.yml", "spicy:", "spicier:");
        d.service.reload();
        assertNull(d.profile().food);
        assertEquals(List.of("+fire_resistance1@900", "-fire_resistance"), d.potions);
        assertNotNull(d.profile().drink);
        d.content = changed(folder, "effects.yml", "movement_speed: 0.04", "movement_speed: 0.2");
        d.service.reload();
        assertEquals(Map.of("effect_drink/movement_speed", 0.2), d.modifiers);
    }

    @Test
    void closingLeavesNothingOn() {
        d.taste(10);
        d.eat("cookies");
        d.service.close();
        assertEquals(Map.of(), d.modifiers);
        d.start();
        d.service.join(d.player);
        assertEquals("sweet", d.profile().food.effect());
    }

    private record DinerMax(Diner d) {
        double max() {
            return 20 + d.modifiers.get("discoveries/max_health");
        }
    }

    /** El contenido del jar con un texto cambiado. */
    static ContentRegistry changed(Path folder, String file, String from, String to) throws IOException {
        Path source = Path.of("src/main/resources");
        for (String dir : List.of("foods", "ingredients", "utensils", "stations", "crops", "effects.yml", "nutrition.yml")) {
            try (Stream<Path> walk = Files.walk(source.resolve(dir))) {
                for (Path path : walk.filter(Files::isRegularFile).toList()) {
                    Path target = folder.resolve(source.relativize(path).toString());
                    Files.createDirectories(target.getParent());
                    Files.writeString(target, Files.readString(path));
                }
            }
        }
        String text = Files.readString(folder.resolve(file));
        assertTrue(text.contains(from), from);
        Files.writeString(folder.resolve(file), text.replace(from, to));
        return ContentRegistry.load(folder, ref -> ref.type().equals("minecraft"));
    }
}
