package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.nutrition.FoodEffect;
import com.sack.rpgroll.cooking.nutrition.Nutrient;
import com.sack.rpgroll.cooking.nutrition.Nutrients;
import com.sack.rpgroll.cooking.nutrition.NutritionRules;
import com.sack.rpgroll.cooking.registry.ContentParser.Invalid;
import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Lee {@code nutrition.yml} y {@code effects.yml}. */
final class NutritionParser {

    private static final double MAX_CHANGE = 0.5;
    private static final String MILK = "milk";

    private final ConfigurationSection s;
    private final Consumer<Problem> problems;

    private NutritionParser(ConfigurationSection s, Consumer<Problem> problems) {
        this.s = s;
        this.problems = problems;
    }

    /** Lo que falta o no vale queda como de fábrica. */
    static NutritionRules rules(ConfigurationSection s, Consumer<Problem> problems) {
        return new NutritionParser(s, problems).read();
    }

    private NutritionRules read() {
        NutritionRules d = NutritionRules.DEFAULT;
        double start = number("start", d.start(), 0, 100);
        double loss = number("loss", d.loss(), 0, 100);
        double gain = number("gain", d.gain(), 0, 100);
        double vanilla = number("vanilla-gain", d.vanillaGain(), 0, 100);
        double drink = number("drink", d.drink(), 0, 100);
        double low = number("levels.low", d.low(), 0, 100);
        double balanced = number("levels.balanced", d.balanced(), 0, 100);
        double excellent = number("levels.excellent", d.excellent(), 0, 100);
        if (low > balanced || balanced > excellent) {
            bad("levels");
            low = d.low();
            balanced = d.balanced();
            excellent = d.excellent();
        }
        double regeneration = number("bonus.regeneration", d.regeneration(), 1, 3);
        double hunger = number("bonus.hunger", d.hunger(), 0.1, 1);
        double speed = number("bonus.speed", d.speed(), 0, MAX_CHANGE);
        List<Integer> streak = steps("variety.streak", d.streak());
        double duration = number("variety.duration", d.duration(), 0, 1);
        List<Integer> hearts = steps("collection.hearts", d.hearts());
        Map<ItemRef, Nutrients> raw = new HashMap<>();
        Nutrients milk = d.milk();
        ConfigurationSection table = s.getConfigurationSection("raw");
        for (String key : table == null ? List.<String>of() : List.copyOf(table.getKeys(false))) {
            Nutrients share = share(key, table.getConfigurationSection(key));
            if (share != null && key.equals(MILK)) {
                milk = share;
            } else if (share != null) {
                raw.put(ItemRef.parse(key), share);
            }
        }
        Map<ItemRef, NutritionRules.Food> foods = new HashMap<>();
        ConfigurationSection others = s.getConfigurationSection("foods");
        for (String key : others == null ? List.<String>of() : List.copyOf(others.getKeys(false))) {
            if (key.equals(MILK)) { // solo es una medida en raw; aquí sería minecraft:milk_bucket
                bad(key);
                continue;
            }
            Nutrients share = share(key, others.getConfigurationSection(key));
            if (share != null) {
                foods.put(ItemRef.parse(key), new NutritionRules.Food(Math.clamp(others.getInt(key + ".hunger"), 0, 20), share));
            }
        }
        return new NutritionRules(start, loss, gain, vanilla, drink, low, balanced, excellent, regeneration, hunger, speed,
                s.getBoolean("penalties", d.penalties()), streak, duration, hearts, Map.copyOf(raw), milk, Map.copyOf(foods));
    }

    private void bad(String key) {
        problems.accept(Problem.error("nutrition.yml", "nutrition", key));
    }

    private double number(String key, double fallback, double min, double max) {
        if (!s.contains(key)) {
            return fallback;
        }
        double value = s.getDouble(key, Double.NaN);
        if (value >= min && value <= max) {
            return value;
        }
        bad(key);
        return fallback;
    }

    /** Cifras que suben. */
    private List<Integer> steps(String key, List<Integer> fallback) {
        if (!s.contains(key)) {
            return fallback;
        }
        List<Integer> out = s.getIntegerList(key);
        for (int i = 0; i < out.size(); i++) {
            if (out.get(i) <= (i == 0 ? 0 : out.get(i - 1))) {
                bad(key);
                return fallback;
            }
        }
        return List.copyOf(out);
    }

    private Nutrients share(String key, ConfigurationSection section) {
        try {
            if (!key.equals(MILK)) {
                ContentParser.ref(key, "nutrition");
            }
            return nutrients(section);
        } catch (Invalid e) {
            bad(key);
            return null;
        }
    }

    static Nutrients nutrients(ConfigurationSection section) throws Invalid {
        if (section == null) {
            throw new Invalid("nutrition", "nutrition");
        }
        Nutrients out = Nutrients.ZERO;
        for (String name : section.getKeys(false)) {
            if (name.equals("hunger")) {
                continue;
            }
            Nutrient n = List.of(Nutrient.values()).stream().filter(x -> x.id().equals(name)).findFirst()
                    .orElseThrow(() -> new Invalid("nutrition", name));
            double amount = section.getDouble(name, Double.NaN);
            if (!(amount >= 0 && amount <= 100)) {
                throw new Invalid("nutrition", name);
            }
            out = out.with(n, amount);
        }
        return out;
    }

    static FoodEffect effect(String id, ConfigurationSection s) throws Invalid {
        ContentParser.checkId(id);
        double seconds = between(s, "seconds", 0, 1, 3600);
        Map<String, Double> attributes = new LinkedHashMap<>();
        for (String key : keys(s, "attributes")) {
            if (!FoodEffect.ATTRIBUTES.contains(key)) {
                throw new Invalid("effect_value", key);
            }
            attributes.put(key, between(s, "attributes." + key, 0, -MAX_CHANGE, MAX_CHANGE));
        }
        Map<String, Integer> potions = new LinkedHashMap<>();
        for (String key : keys(s, "potions")) {
            if (!FoodEffect.POTIONS.contains(key)) {
                throw new Invalid("effect_value", key);
            }
            potions.put(key, (int) between(s, "potions." + key, 0, 1, 5));
        }
        return new FoodEffect(id, texts(s, "name"), texts(s, "about"), (int) (seconds * 20), Map.copyOf(attributes), Map.copyOf(potions),
                between(s, "exhaustion", 1, 0.1, 2), s.getBoolean("freeze-proof"), between(s, "stamina", 0, 0, 100), s.getString("rpgeffects"));
    }

    private static Iterable<String> keys(ConfigurationSection s, String key) {
        ConfigurationSection section = s.getConfigurationSection(key);
        return section == null ? List.of() : section.getKeys(false);
    }

    private static double between(ConfigurationSection s, String key, double fallback, double min, double max) throws Invalid {
        double value = s.contains(key) ? s.getDouble(key, Double.NaN) : fallback;
        if (!(value >= min && value <= max)) {
            throw new Invalid("effect_value", key);
        }
        return value;
    }

    static Map<String, String> texts(ConfigurationSection s, String key) {
        Map<String, String> out = new HashMap<>();
        ConfigurationSection section = s.getConfigurationSection(key);
        if (section != null) {
            section.getKeys(false).forEach(language -> out.put(language, section.getString(language)));
        }
        return Map.copyOf(out);
    }
}
