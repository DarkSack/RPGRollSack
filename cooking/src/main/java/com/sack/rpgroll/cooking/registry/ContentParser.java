package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.chef.ChefRules;
import com.sack.rpgroll.cooking.crop.Climate;
import com.sack.rpgroll.cooking.crop.Crop;
import com.sack.rpgroll.cooking.model.Challenge;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.Shape;
import com.sack.rpgroll.cooking.model.Specialty;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.model.Unlock;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.function.Function;

/** Pasa una sección de YAML a un ítem o a una receta; si algo no vale, lanza {@link Invalid} con el motivo. */
final class ContentParser {

    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    private static final int MAX_TICKS = 72_000; // una hora

    /** El motivo de una entrada que no se puede cargar. */
    static final class Invalid extends Exception {
        final String key;
        final Object[] args;

        Invalid(String key, Object... args) {
            super(key);
            this.key = key;
            this.args = args;
        }
    }

    private final Function<String, List<ItemRef>> tags;

    ContentParser(Function<String, List<ItemRef>> tags) {
        this.tags = tags;
    }

    static void checkId(String id) throws Invalid {
        if (!ID.matcher(id).matches()) {
            throw new Invalid("id", id);
        }
    }

    CookItem item(String id, ConfigurationSection s, ItemKind folderKind) throws Invalid {
        checkId(id);
        ItemKind kind = s.contains("kind") ? constant(ItemKind.class, s.getString("kind"), "kind") : folderKind;
        Map<String, String> names = NutritionParser.texts(s, "name");
        String utensil = s.getString("utensil");
        if ((kind == ItemKind.UTENSIL) != (utensil != null)) {
            throw new Invalid("utensil", String.valueOf(utensil));
        }
        int durability = s.getInt("durability", utensil == null ? 0 : 200);
        double speed = s.getDouble("speed", 1);
        int maxStack = s.getInt("max-stack", utensil == null && kind != ItemKind.FEAST ? 64 : 1);
        int portions = kind == ItemKind.FEAST ? s.getInt("portions", 8) : 0;
        if (kind == ItemKind.FEAST && (portions < 2 || portions > 16)) {
            throw new Invalid("item_numbers");
        }
        if (durability < 0 || !(speed > 0) || maxStack < 1 || maxStack > 99 || s.getInt("hunger") < 0
                || s.getInt("hydration") < 0 || s.getInt("hydration") > 100) {
            throw new Invalid("item_numbers");
        }
        return new CookItem(id, kind, names, s.getString("fallback", "PAPER").toUpperCase(Locale.ROOT),
                s.contains("vessel") ? ref(s.getString("vessel"), "vessel") : null, utensil, durability, speed, maxStack,
                s.contains("hunger") ? s.getInt("hunger") : null, s.getString("effect"),
                s.contains("hydration") ? s.getInt("hydration") : null,
                s.contains("nutrition") ? NutritionParser.nutrients(s.getConfigurationSection("nutrition")) : null, portions, keeps(s));
    }

    /** {@code always} es 0. */
    private static Integer keeps(ConfigurationSection s) throws Invalid {
        String text = s.getString("keeps");
        if (text == null) {
            return null;
        }
        if (text.equals("always")) {
            return 0;
        }
        if (!text.matches("[1-9]\\d{0,3}")) {
            throw new Invalid("item_numbers");
        }
        return Integer.valueOf(text);
    }

    Recipe recipe(String id, ConfigurationSection s, ItemRef output, ItemRef vessel) throws Invalid {
        checkId(id);
        String station = s.getString("station", "");
        StationKind kind = StationKind.byId(station).filter(k -> k != StationKind.SINK)
                .orElseThrow(() -> new Invalid("station", station));
        if (s.contains("ingredients") && !s.isList("ingredients")) {
            throw new Invalid("ingredients", Recipe.MAX_PARTS);
        }
        List<Part> parts = parts(s.getList("ingredients", List.of()));
        int water = s.getInt("water", 0);
        int milk = s.getInt("milk", 0);
        if (water < 0 || water > Recipe.TANK || milk < 0 || milk > Recipe.TANK) {
            throw new Invalid("liquid", Recipe.TANK);
        }
        if (parts.size() > Recipe.MAX_PARTS || parts.isEmpty() && water + milk == 0) {
            throw new Invalid("ingredients", Recipe.MAX_PARTS);
        }
        int amount = s.getInt("amount", 1);
        if (amount < 1 || amount > 64) {
            throw new Invalid("amount", amount);
        }
        int ticks = s.getInt("duration_ticks", 0);
        if (ticks < 1 || ticks > MAX_TICKS) {
            throw new Invalid("ticks", ticks);
        }
        Heat heat = s.contains("heat") ? constant(Heat.class, s.getString("heat"), "heat") : kind.defaultHeat();
        ConfigurationSection extra = s.getConfigurationSection("byproduct");
        return new Recipe(id, kind, parts, water, milk, output, amount, ticks, heat, s.getString("utensil"), vessel,
                extra == null ? null : ref(extra.getString("item"), "byproduct"),
                extra == null ? 0 : Math.clamp(extra.getInt("amount", 1), 1, 64),
                s.contains("specialty") ? constant(Specialty.class, s.getString("specialty"), "specialty") : null, unlock(s));
    }

    private static Unlock unlock(ConfigurationSection s) {
        ConfigurationSection unlock = s.getConfigurationSection("unlock");
        if (unlock == null) {
            return null;
        }
        int level = unlock.getInt("level", 0);
        if (level < 0 || level > ChefRules.MAX_LEVEL || unlock.contains("level") && !unlock.isInt("level")
                || !Set.of("level", "challenge", "dish").containsAll(unlock.getKeys(false))) {
            return new Unlock(0, unlock.getValues(false).toString(), null); // un desafío que no existe: se avisa y queda abierta
        }
        return new Unlock(level, unlock.getString("challenge"), unlock.getString("dish"));
    }

    static Challenge challenge(String id, ConfigurationSection s) throws Invalid {
        checkId(id);
        Quality quality = s.contains("quality") ? constant(Quality.class, s.getString("quality"), "challenge") : null;
        int count = s.getInt("count");
        if (count < 1 || quality != null && s.contains("dish")) {
            throw new Invalid("challenge", s.getValues(false).keySet());
        }
        return new Challenge(id, NutritionParser.texts(s, "name"), s.getString("dish"), quality, count);
    }

    Shape craft(String id, ConfigurationSection s) throws Invalid {
        List<String> rows = s == null ? List.of() : s.getStringList("shape");
        ConfigurationSection section = s == null ? null : s.getConfigurationSection("keys");
        if (section == null || rows.isEmpty() || rows.size() > 3 || rows.stream().anyMatch(r -> r.isEmpty() || r.length() > 3
                || r.length() != rows.getFirst().length())) {
            throw new Invalid("craft");
        }
        // Cada letra con su ítem y ninguna de más: con una que sobra, el servidor no admite la receta.
        Set<String> letters = String.join("", rows).replace(" ", "").chars().mapToObj(Character::toString).collect(Collectors.toSet());
        if (letters.isEmpty() || !letters.equals(section.getKeys(false))) {
            throw new Invalid("craft");
        }
        Map<Character, ItemRef> keys = new HashMap<>();
        for (String key : letters) {
            keys.put(key.charAt(0), ref(section.getString(key), "craft"));
        }
        return new Shape(id, rows, Map.copyOf(keys), Math.clamp(s.getInt("amount", 1), 1, 64));
    }

    Crop crop(String id, ConfigurationSection s) throws Invalid {
        checkId(id);
        Crop.Form form = constant(Crop.Form.class, s.getString("form", "plant"), "crop");
        ConfigurationSection harvest = section(s, "harvest");
        ConfigurationSection climate = section(s, "climate");
        ConfigurationSection from = section(s, "seed_from");
        boolean tree = form == Crop.Form.TREE;
        Crop.Bed bed = constant(Crop.Bed.class, s.getString("soil", tree ? "dirt" : "farmland"), "crop");
        if (tree && bed != Crop.Bed.DIRT) {
            throw new Invalid("crop", "soil");
        }
        int stage = number(s, "stage_ticks", 1, MAX_TICKS);
        int fruit = tree ? number(s, "fruit_ticks", 1, MAX_TICKS) : 0;
        int min = number(harvest, "min", 1, 64);
        int max = number(harvest, "max", min, 64);
        int regrow = harvest.contains("regrow") ? number(harvest, "regrow", 0, Crop.RIPE - 1) : Crop.REPLANT;
        Set<Climate.Heat> heat = constants(Climate.Heat.class, climate, "heat");
        ConfigurationSection shape = tree ? section(s, "tree") : null;
        return new Crop(id, ref(s.getString("item"), "crop"), ref(s.getString("seed"), "seed"), form, bed,
                constant(Crop.Light.class, s.getString("light", "sun"), "crop"),
                heat.isEmpty() ? Set.of(Climate.Heat.values()) : heat, constants(Climate.Damp.class, climate, "damp"), stage, fruit,
                min, max, regrow,
                new Crop.SeedSource(blocks(from.getStringList("blocks")), constants(Climate.Heat.class, from, "heat"),
                        constants(Climate.Damp.class, from, "damp"), Set.copyOf(from.getStringList("biomes")), chance(from, "chance"),
                        Set.copyOf(from.getStringList("chests")), chance(from, "chest_chance")),
                tree ? new Crop.TreeShape(block(shape, "log", "_LOG", "_WOOD", "_STEM", "_HYPHAE"), block(shape, "leaves", "_LEAVES")) : null);
    }

    private static ConfigurationSection section(ConfigurationSection s, String key) throws Invalid {
        ConfigurationSection found = s.getConfigurationSection(key);
        if (found == null) {
            throw new Invalid("crop", key);
        }
        return found;
    }

    private static double chance(ConfigurationSection s, String key) throws Invalid {
        double chance = s.getDouble(key);
        if (!(chance >= 0 && chance <= 1)) {
            throw new Invalid("crop", key);
        }
        return chance;
    }

    private static int number(ConfigurationSection s, String key, int min, int max) throws Invalid {
        int value = s.getInt(key, min - 1);
        if (value < min || value > max) {
            throw new Invalid("crop", key);
        }
        return value;
    }

    private static <E extends Enum<E>> Set<E> constants(Class<E> type, ConfigurationSection s, String key) throws Invalid {
        Set<E> out = EnumSet.noneOf(type);
        for (String text : s.getStringList(key)) {
            out.add(constant(type, text, "climate"));
        }
        return out;
    }

    private static Set<Material> blocks(List<String> names) throws Invalid {
        Set<Material> out = EnumSet.noneOf(Material.class);
        for (String name : names) {
            out.add(block(name));
        }
        return out;
    }

    /** Un palo o una espada también son un Material, y fallarían al crecer el árbol. */
    private static Material block(ConfigurationSection s, String key, String... endings) throws Invalid {
        Material material = block(s.getString(key));
        for (String ending : endings) {
            if (material.name().endsWith(ending)) {
                return material;
            }
        }
        throw new Invalid("material", s.getString(key));
    }

    private static Material block(String name) throws Invalid {
        Material material = Material.getMaterial(String.valueOf(name).toUpperCase(Locale.ROOT));
        if (material == null) {
            throw new Invalid("material", String.valueOf(name));
        }
        return material;
    }

    private List<Part> parts(List<?> raw) throws Invalid {
        List<Part> out = new ArrayList<>();
        for (Object entry : raw) {
            if (!(entry instanceof Map<?, ?> map)) {
                throw new Invalid("ingredients", Recipe.MAX_PARTS);
            }
            List<ItemRef> options = new ArrayList<>();
            if (map.get("item") != null) {
                options.add(ref(String.valueOf(map.get("item")), "ingredients"));
            }
            if (map.get("any") instanceof List<?> any) {
                for (Object option : any) {
                    options.add(ref(String.valueOf(option), "ingredients"));
                }
            }
            if (map.get("tag") != null) {
                options.addAll(tags.apply(String.valueOf(map.get("tag"))));
            }
            Object amount = map.get("amount");
            try {
                out.add(new Part(options.stream().distinct().toList(), amount == null ? 1 : amount instanceof Integer n ? n : 0));
            } catch (IllegalArgumentException e) {
                throw new Invalid("ingredients", Recipe.MAX_PARTS);
            }
        }
        return out;
    }

    static ItemRef ref(String text, String key) throws Invalid {
        try {
            return ItemRef.parse(text);
        } catch (IllegalArgumentException e) {
            throw new Invalid(key, String.valueOf(text));
        }
    }

    private static <E extends Enum<E>> E constant(Class<E> type, String text, String key) throws Invalid {
        try {
            return Enum.valueOf(type, String.valueOf(text).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new Invalid(key, String.valueOf(text));
        }
    }
}
