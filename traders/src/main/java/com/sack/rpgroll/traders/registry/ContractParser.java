package com.sack.rpgroll.traders.registry;

import com.sack.rpgroll.traders.contract.ContractDef;
import com.sack.rpgroll.traders.contract.ContractType;
import com.sack.rpgroll.traders.contract.Goal;
import com.sack.rpgroll.traders.contract.Reward;
import com.sack.rpgroll.traders.contract.Slot;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** El bloque {@code templates} de {@code contracts.yml}. Una variante rota no se lleva por delante a las demás. */
final class ContractParser {

    /** Quests guarda las misiones por id en un YAML: un punto partiría la ruta. */
    private static final Pattern ID = Pattern.compile("[a-z0-9_-]+");

    private ContractParser() {
    }

    static List<ContractDef> templates(ConfigurationSection s, Consumer<String> problems) {
        List<ContractDef> out = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (String key : s == null ? List.<String>of() : List.copyOf(s.getKeys(false))) {
            String path = "templates." + key;
            try {
                requireId(key, path);
                Template t = new Template(key, path, section(s, key, path));
                ConfigurationSection variants = section(t.yaml, "variants", path + ".variants");
                for (String variant : variants.getKeys(false)) {
                    String at = path + ".variants." + variant;
                    try {
                        requireId(variant, at);
                        ContractDef c = t.variant(variant, at, section(variants, variant, at));
                        if (!ids.add(c.id())) {
                            throw bad(at, "se llama igual que otro encargo: " + c.id());
                        }
                        out.add(c);
                    } catch (IllegalArgumentException e) {
                        problems.accept(e.getMessage() + ". Se salta.");
                    }
                }
            } catch (IllegalArgumentException e) {
                problems.accept(e.getMessage() + ". Se salta.");
            }
        }
        return List.copyOf(out);
    }

    /** Lo que comparten las variantes. */
    private static final class Template {

        private final String id;
        private final ConfigurationSection yaml;
        private final ContractType type;
        private final Material icon;
        private final Slot slot;
        private final Duration duration;
        private final Duration cooldown;
        private final Map<String, String> levels = new HashMap<>();
        private String permission;

        private Template(String id, String path, ConfigurationSection c) {
            this.id = id;
            this.yaml = c;
            type = enumOf(ContractType.class, c.getString("type", ""), path + ".type");
            icon = material(c.getString("icon", "PAPER"), path + ".icon");
            slot = enumOf(Slot.class, c.getString("slot", "daily"), path + ".slot");
            duration = duration(c, "duration", path);
            if (duration == null || duration.compareTo(Duration.ofMinutes(1)) < 0) {
                throw bad(path + ".duration", "falta o es de menos de 1 minuto");
            }
            cooldown = duration(c, "cooldown", path);
            requires(path + ".requires");
        }

        private void requires(String path) {
            if (!yaml.isSet("requires")) {
                return;
            }
            ConfigurationSection s = section(yaml, "requires", path);
            for (String key : s.getKeys(false)) {
                switch (key) {
                    case "permission" -> permission = text(s, key, path);
                    case "reputation" -> {
                        ConfigurationSection r = section(s, key, path + "." + key);
                        for (String target : r.getKeys(false)) {
                            levels.put(target.toLowerCase(Locale.ROOT),
                                    text(r, target, path + "." + key).toLowerCase(Locale.ROOT));
                        }
                    }
                    // Pasarlo por alto dejaría el encargo abierto a todos.
                    default -> throw bad(path + "." + key, "no existe; puede ser reputation o permission");
                }
            }
        }

        private ContractDef variant(String variant, String path, ConfigurationSection v) {
            Goal goal = goal(v, path);
            ConfigurationSection reward = v.isSet("reward") ? v : yaml;
            return new ContractDef(id, variant, type, yaml.getString("title", id), text(v, "name", path), icon,
                    yaml.getString("rarity", "common").toLowerCase(Locale.ROOT), slot, duration, cooldown,
                    Map.copyOf(levels), permission, goal, reward(reward, path + ".reward"));
        }

        private Goal goal(ConfigurationSection v, String path) {
            int amount = type == ContractType.EXPLORE ? 1 : v.getInt("amount", 0);
            if (amount < 1) {
                throw bad(path + ".amount", "debe ser un entero de 1 o más");
            }
            return switch (type) {
                case DELIVERY -> new Goal(null, Map.of(), item(v, path), amount);
                case CRAFT -> new Goal("CRAFT_ITEM", Map.of("item", item(v, path).toString()), null, amount);
                case COOK -> new Goal("COOK_ITEM", Map.of("item", item(v, path).toString()), null, amount);
                case FARM -> new Goal("HARVEST_CROP", Map.of("crop", crop(text(v, "crop", path), path + ".crop")), null, amount);
                case GATHER -> {
                    ItemRef item = item(v, path);
                    if (!item.type().equals("minecraft")) {
                        throw bad(path + ".item", "solo puede ser un ítem de Minecraft: " + item);
                    }
                    yield new Goal("COLLECT_ITEM",
                            Map.of("material", item.id().toUpperCase(Locale.ROOT)), null, amount);
                }
                case HUNT -> {
                    if (v.isSet("entity") == v.isSet("mob")) {
                        throw bad(path, "necesita entity o mob, uno de los dos");
                    }
                    yield v.isSet("mob")
                            ? new Goal("KILL_RPG_MOB", Map.of("mob", text(v, "mob", path).toLowerCase(Locale.ROOT)),
                                    null, amount)
                            : new Goal("KILL_ENTITY", Map.of("entity",
                                    enumOf(EntityType.class, text(v, "entity", path), path + ".entity").name()),
                                    null, amount);
                }
                case DUNGEON -> {
                    String dungeon = text(v, "dungeon", path).toLowerCase(Locale.ROOT);
                    yield new Goal("CLEAR_DUNGEON", dungeon.equals("any") ? Map.of() : Map.of("dungeon", dungeon), null,
                            amount);
                }
                case EXPLORE -> {
                    if (v.isSet("region") == v.isSet("world")) {
                        throw bad(path, "necesita region, o world con x, y, z y radius");
                    }
                    yield v.isSet("region")
                            ? new Goal("DISCOVER_REGION", Map.of("region", text(v, "region", path)), null, 1)
                            : new Goal("REACH_LOCATION", Map.of("world", text(v, "world", path),
                                    "x", number(v, "x", path), "y", number(v, "y", path), "z", number(v, "z", path),
                                    "radius", number(v, "radius", path)), null, 1);
                }
            };
        }
    }

    private static Reward reward(ConfigurationSection owner, String path) {
        ConfigurationSection r = section(owner, "reward", path);
        double money = r.isSet("money") ? r.getDouble("money", Double.NaN) : 0;
        if (!(money >= 0 && Double.isFinite(money))) {
            throw bad(path + ".money", "no es un número válido, de 0 o más");
        }
        List<ItemStackDef> items = TradeParser.items(r, "items", "contracts.yml: " + path);
        Map<String, Double> reputation = TradeParser.reputation(r, "contracts.yml: " + path);
        if (money == 0 && items.isEmpty() && reputation.isEmpty()) {
            throw bad(path, "está vacío: pon money, items o reputation");
        }
        return new Reward(money, r.getString("currency"), items, Map.copyOf(reputation));
    }

    private static ItemRef item(ConfigurationSection v, String path) {
        ItemRef item = ItemRef.parse(text(v, "item", path));
        if (item.type().equals("minecraft")) {
            material(item.id(), path + ".item");
        }
        return item;
    }

    /** El bloque de Minecraft, o {@code rpgcooking:tomato}. */
    private static String crop(String raw, String path) {
        String id = raw.toLowerCase(Locale.ROOT);
        return id.matches("rpgcooking:[a-z0-9_]+") ? id : material(raw, path).name();
    }

    private static Material material(String raw, String path) {
        Material m = Material.matchMaterial(raw.trim().toUpperCase(Locale.ROOT));
        if (m == null) {
            throw bad(path, "no existe en Minecraft: " + raw);
        }
        return m;
    }

    private static String number(ConfigurationSection s, String key, String path) {
        double v = s.getDouble(key, Double.NaN);
        if (!Double.isFinite(v) || key.equals("radius") && v <= 0) {
            throw bad(path + "." + key, "falta o no es un número válido");
        }
        return Double.toString(v);
    }

    private static String text(ConfigurationSection s, String key, String path) {
        String value = s.getString(key, "").trim();
        if (value.isEmpty()) {
            throw bad(path + "." + key, "falta");
        }
        return value;
    }

    private static Duration duration(ConfigurationSection s, String key, String path) {
        try {
            return s.isSet(key) ? TraderParser.duration(s.getString(key)) : null;
        } catch (IllegalArgumentException e) {
            throw bad(path + "." + key, e.getMessage());
        }
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, String raw, String path) {
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw bad(path, raw.isBlank() ? "falta" : "desconocido: " + raw);
        }
    }

    static ConfigurationSection section(ConfigurationSection s, String key, String path) {
        ConfigurationSection child = s.getConfigurationSection(key);
        if (child == null || child.getKeys(false).isEmpty()) {
            throw bad(path, "falta o está vacío");
        }
        return child;
    }

    static void requireId(String id, String path) {
        if (!ID.matcher(id).matches()) {
            throw bad(path, "solo puede llevar letras minúsculas sin acentos, números, _ y -");
        }
    }

    static IllegalArgumentException bad(String path, String why) {
        return new IllegalArgumentException("contracts.yml: " + path + " " + why);
    }
}
