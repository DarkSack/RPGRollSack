package com.sack.rpgroll.enchantments.core;

import com.sack.rpgroll.common.content.ContentParser;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Convierte un YAML de enchantments/ en un {@link CustomEnchantment}. Todos
 * los bloques ("categories", "trigger", "conditions", "levels", "effects")
 * son opcionales salvo "id" — cada uno cae a un default seguro si falta.
 */
public class EnchantmentParser implements ContentParser<CustomEnchantment> {

    @Override
    public CustomEnchantment parse(YamlConfiguration config) {

        String id = config.getString("id");
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("archivo sin campo obligatorio 'id'");
        }

        String displayName = config.getString("display-name", id);
        Rarity rarity = parseRarity(config.getString("rarity"));
        int maxLevel = config.getInt("max-level", 1);

        Set<EnchantCategory> categories = parseCategories(config.getStringList("categories"));
        List<Material> allowedItems = parseMaterials(config.getStringList("allowed-items"));
        List<String> conflicts = upperCaseAll(config.getStringList("conflicts"));

        Set<Trigger> triggers = parseTriggers(config.getStringList("trigger"));
        List<String> conditions = config.getStringList("conditions");
        double chance = parseChance(config.get("chance"));

        Map<Integer, Map<String, Double>> levelData = parseLevels(config.getConfigurationSection("levels"));
        List<EnchantEffect> effects = parseEffects(config.getList("effects"));

        CustomEnchantment.Extras extras = new CustomEnchantment.Extras(
                stringOrList(config.get("description")), chanceFormula(config.get("chance")),
                config.getString("cooldown"), parseSlots(config.getStringList("slots")),
                parseAbilities(config.getMapList("abilities")));

        return new CustomEnchantment(id, displayName, rarity, categories, allowedItems, maxLevel,
                levelData, conflicts, triggers, conditions, chance, effects, extras);
    }

    /**
     * Lo que el archivo trae mal escrito y se ignora al leerlo (un trigger o un efecto que no existe...).
     * El juego no avisa de nada: el encantamiento simplemente no hace esa parte.
     */
    public static List<String> problems(YamlConfiguration config) {

        List<String> out = new ArrayList<>();

        config.getStringList("categories").stream().filter(c -> EnchantCategory.fromString(c) == null)
                .forEach(c -> out.add("categoría desconocida: " + c));
        config.getStringList("allowed-items").stream().filter(m -> Material.matchMaterial(m.trim()) == null)
                .forEach(m -> out.add("material desconocido: " + m));
        config.getStringList("slots").stream().filter(s -> slot(s) == null)
                .forEach(s -> out.add("ranura desconocida: " + s));

        if (config.getString("rarity") != null && !isEnum(Rarity.class, config.getString("rarity"))) {
            out.add("rareza desconocida: " + config.getString("rarity"));
        }

        abilityProblems(config.getStringList("trigger"), config.getList("effects"), out);

        for (Map<?, ?> ability : config.getMapList("abilities")) {
            abilityProblems(stringOrList(ability.get("trigger")),
                    ability.get("effects") instanceof List<?> list ? list : null, out);
        }

        return out;
    }

    private static void abilityProblems(List<String> triggers, List<?> effects, List<String> out) {

        triggers.stream().filter(t -> !isEnum(Trigger.class, t)).forEach(t -> out.add("trigger desconocido: " + t));

        if (effects == null) {
            return;
        }

        if (triggers.isEmpty()) {
            out.add("hay efectos sin ningún trigger: no se dispararán nunca");
        }

        for (Object effect : effects) {
            Object type = effect instanceof Map<?, ?> map ? map.get("type") : effect;
            if (type == null || !isEnum(EnchantEffectType.class, type.toString())) {
                out.add("efecto desconocido: " + type);
            }
        }
    }

    private static <T extends Enum<T>> boolean isEnum(Class<T> type, String raw) {
        try {
            Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT));
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static List<String> stringOrList(Object raw) {

        if (raw == null) {
            return List.of();
        }

        return raw instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of(raw.toString());
    }

    /** La probabilidad cuando es una fórmula ("10 + 5 * {level}"); vacía si es un número normal. */
    private static String chanceFormula(Object raw) {

        if (raw == null) {
            return "";
        }

        String value = withoutPercent(raw);

        try {
            Double.parseDouble(value);
            return "";
        } catch (NumberFormatException e) {
            return value.contains("{") ? value : "";
        }
    }

    private static String withoutPercent(Object raw) {
        String value = raw.toString().trim();
        return value.endsWith("%") ? value.substring(0, value.length() - 1).trim() : value;
    }

    private Set<EquipmentSlot> parseSlots(List<String> raw) {

        Set<EquipmentSlot> slots = EnumSet.noneOf(EquipmentSlot.class);
        raw.stream().map(EnchantmentParser::slot).filter(java.util.Objects::nonNull).forEach(slots::add);
        return slots;
    }

    private static EquipmentSlot slot(String raw) {
        try {
            return EquipmentSlot.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private List<Ability> parseAbilities(List<Map<?, ?>> raw) {

        List<Ability> abilities = new ArrayList<>();

        for (Map<?, ?> map : raw) {

            List<EnchantEffect> effects = parseEffects(map.get("effects") instanceof List<?> list ? list : null);

            if (effects.isEmpty()) {
                continue;
            }

            Object chance = map.get("chance");
            Object cooldown = map.get("cooldown");
            abilities.add(new Ability(parseTriggers(stringOrList(map.get("trigger"))),
                    stringOrList(map.get("conditions")), chance == null ? null : withoutPercent(chance),
                    cooldown == null ? null : cooldown.toString(), effects));
        }

        return abilities;
    }

    private Rarity parseRarity(String raw) {

        if (raw == null || raw.isBlank()) {
            return Rarity.COMMON;
        }

        try {
            return Rarity.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Rarity.COMMON;
        }
    }

    private Set<EnchantCategory> parseCategories(List<String> raw) {

        Set<EnchantCategory> categories = new LinkedHashSet<>();

        for (String value : raw) {
            EnchantCategory category = EnchantCategory.fromString(value);
            if (category != null) {
                categories.add(category);
            }
        }

        return categories;
    }

    private List<Material> parseMaterials(List<String> raw) {

        List<Material> materials = new ArrayList<>();

        for (String value : raw) {
            try {
                materials.add(Material.valueOf(value.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
            }
        }

        return materials;
    }

    private List<String> upperCaseAll(List<String> raw) {

        List<String> result = new ArrayList<>();

        for (String value : raw) {
            result.add(value.trim().toUpperCase(Locale.ROOT));
        }

        return result;
    }

    private Set<Trigger> parseTriggers(List<String> raw) {

        Set<Trigger> triggers = EnumSet.noneOf(Trigger.class);

        for (String value : raw) {
            try {
                triggers.add(Trigger.valueOf(value.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
            }
        }

        return triggers;
    }

    private double parseChance(Object raw) {

        if (raw == null) {
            return 100.0;
        }

        String value = raw.toString().trim();

        try {
            if (value.endsWith("%")) {
                return Double.parseDouble(value.substring(0, value.length() - 1));
            }
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return 100.0;
        }
    }

    private Map<Integer, Map<String, Double>> parseLevels(ConfigurationSection section) {

        Map<Integer, Map<String, Double>> levels = new HashMap<>();

        if (section == null) {
            return levels;
        }

        for (String levelKey : section.getKeys(false)) {

            int level;
            try {
                level = Integer.parseInt(levelKey.trim());
            } catch (NumberFormatException e) {
                continue;
            }

            ConfigurationSection levelSection = section.getConfigurationSection(levelKey);
            if (levelSection == null) {
                continue;
            }

            Map<String, Double> data = new HashMap<>();

            for (String dataKey : levelSection.getKeys(false)) {
                if (levelSection.get(dataKey) instanceof Number number) {
                    data.put(dataKey, number.doubleValue());
                }
            }

            levels.put(level, data);
        }

        return levels;
    }

    private List<EnchantEffect> parseEffects(List<?> raw) {

        List<EnchantEffect> effects = new ArrayList<>();

        if (raw == null) {
            return effects;
        }

        for (Object entry : raw) {

            if (entry instanceof String simple) {
                parseSimpleEffect(simple).ifPresent(effects::add);
                continue;
            }

            if (entry instanceof Map<?, ?> map) {
                parseDetailedEffect(map).ifPresent(effects::add);
            }
        }

        return effects;
    }

    private Optional<EnchantEffect> parseSimpleEffect(String raw) {

        try {
            return Optional.of(
                    new EnchantEffect(EnchantEffectType.valueOf(raw.trim().toUpperCase(Locale.ROOT)), Map.of()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private Optional<EnchantEffect> parseDetailedEffect(Map<?, ?> map) {

        Object typeObj = map.get("type");
        if (typeObj == null) {
            return Optional.empty();
        }

        EnchantEffectType type;
        try {
            type = EnchantEffectType.valueOf(typeObj.toString().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }

        Map<String, String> params = new HashMap<>();

        for (var mapEntry : map.entrySet()) {

            String key = mapEntry.getKey().toString();

            if (key.equals("type") || mapEntry.getValue() == null) {
                continue;
            }

            // Una lista (las condiciones de un efecto) se guarda como una sola condición con "&&".
            params.put(key, mapEntry.getValue() instanceof List<?> list
                    ? String.join(key.equals("conditions") ? " && " : ",", stringOrList(list))
                    : mapEntry.getValue().toString());
        }

        return Optional.of(new EnchantEffect(type, params));
    }

}
