package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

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

    private final Map<String, List<ItemRef>> tags;

    ContentParser(Map<String, List<ItemRef>> tags) {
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
        Map<String, String> names = new HashMap<>();
        ConfigurationSection name = s.getConfigurationSection("name");
        if (name != null) {
            name.getKeys(false).forEach(language -> names.put(language, name.getString(language)));
        }
        String utensil = s.getString("utensil");
        if ((kind == ItemKind.UTENSIL) != (utensil != null)) {
            throw new Invalid("utensil", String.valueOf(utensil));
        }
        int durability = s.getInt("durability", utensil == null ? 0 : 200);
        double speed = s.getDouble("speed", 1);
        int maxStack = s.getInt("max-stack", utensil == null ? 64 : 1);
        if (durability < 0 || !(speed > 0) || maxStack < 1 || maxStack > 99) {
            throw new Invalid("item_numbers");
        }
        return new CookItem(id, kind, names, s.getString("fallback", "PAPER").toUpperCase(Locale.ROOT),
                s.contains("vessel") ? ref(s.getString("vessel"), "vessel") : null, utensil, durability, speed, maxStack,
                s.contains("hunger") ? s.getInt("hunger") : null);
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
                extra == null ? 0 : Math.clamp(extra.getInt("amount", 1), 1, 64));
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
                options.addAll(tags.getOrDefault(String.valueOf(map.get("tag")), List.of()));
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
