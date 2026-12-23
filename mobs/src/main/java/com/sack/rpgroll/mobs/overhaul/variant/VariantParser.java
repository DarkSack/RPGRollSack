package com.sack.rpgroll.mobs.overhaul.variant;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.mobs.core.MobModel;
import com.sack.rpgroll.mobs.core.MobParser;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Lee un YAML de {@code variants/}. Solo {@code id} y {@code entity} son
 * obligatorios. Reutiliza los lectores de {@link MobParser} para skills,
 * modelo y resistencias, así una variante se escribe igual que un mob.
 */
public class VariantParser implements ContentParser<VariantDefinition> {

    private static final String MULTIPLIER = "_multiplier";

    private final MobParser mobParser = new MobParser();

    @Override
    public VariantDefinition parse(YamlConfiguration config) {

        String id = config.getString("id");
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("variante sin campo obligatorio 'id'");
        }

        String entity = config.getString("entity");
        if (entity == null || entity.isBlank()) {
            throw new IllegalArgumentException("variante '" + id + "' sin campo obligatorio 'entity'");
        }
        entity = entity.trim().toUpperCase(Locale.ROOT);

        List<String> warnings = new ArrayList<>();

        Map<String, Double> stats = new HashMap<>();
        Map<String, Double> multipliers = new HashMap<>();
        mobParser.parseNumberMap(config.getConfigurationSection("stats")).forEach((stat, value) -> {
            if (stat.endsWith(MULTIPLIER)) {
                multipliers.put(stat.substring(0, stat.length() - MULTIPLIER.length()), value);
            } else {
                stats.put(stat, value);
            }
        });

        ConfigurationSection modelSection = config.getConfigurationSection("model");
        MobModel model = mobParser.parseModel(modelSection, entity);
        String fallbackParticle = null;
        if (modelSection != null) {
            String modelId = modelSection.getString("id");
            if (modelId != null && !modelId.isBlank()) {
                model = new MobModel(model.baseEntityType(), model.scale(), model.glow(), model.invisible(),
                        model.equipment(), modelId, model.skins());
            }
            fallbackParticle = modelSection.getString("fallback-particle");
        }

        boolean original = config.getBoolean("original");
        boolean fauna = !original && VariantDefinition.fauna(entity);
        VariantRules rules = parseRules(config, modelSection, id, fauna, warnings);

        return new VariantDefinition(
                id,
                entity,
                config.getString("family", original ? id : null),
                config.getString("display-name", id),
                parseConditions(config.getConfigurationSection("conditions")),
                parseSpawn(config.getConfigurationSection("spawn"), fauna, warnings),
                stats,
                multipliers,
                config.getStringList("abilities"),
                mobParser.parseSkills(config.getList("skills")),
                config.getStringList("traits"),
                config.getString("loot-table"),
                config.getBoolean("replace-vanilla-loot", original),
                model,
                fallbackParticle,
                mobParser.parseNumberMap(config.getConfigurationSection("resistances")),
                mobParser.parseWeaknesses(config.getList("weaknesses")),
                config.getBoolean("inherit-on-transform", true),
                config.getString("bestiary.rarity", "common"),
                warnings,
                rules);
    }

    private static VariantRules parseRules(YamlConfiguration config, ConfigurationSection model, String id,
            boolean fauna, List<String> warnings) {

        ConfigurationSection hide = config.getConfigurationSection("hide");
        if (hide != null) {
            // Solo para que un nombre mal escrito falle al cargar: la mezcla con el rasgo la hace TraitEngine.
            HideSettings.from(hide, HideSettings.LEGACY, "variante '" + id + "'");
        }

        Map<String, String> animations = new HashMap<>();
        ConfigurationSection names = model == null ? null : model.getConfigurationSection("animations");
        if (names != null) {
            names.getKeys(false).forEach(key -> animations.put(key.toLowerCase(Locale.ROOT), names.getString(key)));
        }

        Set<Material> food = EnumSet.noneOf(Material.class);
        for (String name : config.getStringList("food")) {
            Material item = Material.matchMaterial(name.trim());
            if (item == null) {
                warnings.add("food: no existe el objeto '" + name + "'");
            } else {
                food.add(item);
            }
        }

        double babyScale = model == null ? VariantRules.BABY_SCALE
                : model.getDouble("baby-scale", VariantRules.BABY_SCALE);
        if (babyScale <= 0) {
            warnings.add("model.baby-scale " + babyScale + " tiene que ser mayor que 0: se usa "
                    + VariantRules.BABY_SCALE);
            babyScale = VariantRules.BABY_SCALE;
        }

        return new VariantRules(hide, forbid(config, "forbid", warnings), forbid(config, "allow", warnings),
                model == null || model.getBoolean("hide-equipment", true), animations,
                config.getBoolean("inherit", fauna), food, babyScale,
                model == null ? Set.of() : Set.copyOf(model.getStringList("wool-bones")),
                config.getBoolean("original"), Set.copyOf(lower(config.getStringList("remove-goals"))),
                Set.copyOf(lower(config.getStringList("last-goals"))),
                VariantSounds.from(config.getConfigurationSection("sounds")),
                config.isString("ai-profile") ? config.getString("ai-profile").trim().toLowerCase(Locale.ROOT) : null);
    }

    private static Set<Forbid> forbid(YamlConfiguration config, String key, List<String> warnings) {
        Set<Forbid> result = EnumSet.noneOf(Forbid.class);
        for (String name : config.getStringList(key)) {
            Forbid.of(name).ifPresentOrElse(result::add,
                    () -> warnings.add(key + ": no existe '" + name + "'; vale " + List.of(Forbid.values())));
        }
        return result;
    }

    private VariantSpawn parseSpawn(ConfigurationSection section, boolean fauna, List<String> warnings) {

        if (section == null) {
            return new VariantSpawn(0, null, 1, null);
        }

        double chance = section.getDouble("replacement_chance", 0);
        if (chance > 1) {
            warnings.add("replacement_chance " + chance + " es mayor que 1 (va de 0 a 1): se usa 1");
        }

        Set<String> reasons = new LinkedHashSet<>();
        for (String reason : section.getStringList("reasons")) {
            reasons.add(reason.trim().toUpperCase(Locale.ROOT));
        }

        String roll = section.getString("roll", fauna ? "herd" : "each").trim().toLowerCase(Locale.ROOT);
        if (!roll.equals("herd") && !roll.equals("each")) {
            warnings.add("spawn.roll: no existe '" + roll + "'; vale herd (la manada entera) o each (cada una)");
            roll = fauna ? "herd" : "each";
        }

        return new VariantSpawn(chance, reasons, section.getDouble("weight", 1), section.getStringList("extra"),
                roll.equals("herd"));
    }

    private VariantConditions parseConditions(ConfigurationSection section) {

        if (section == null) {
            return VariantConditions.none();
        }

        int hourMin = -1;
        int hourMax = -1;
        String hour = section.getString("hour");
        if (hour != null && hour.contains("-")) {
            String[] parts = hour.split("-", 2);
            try {
                hourMin = Integer.parseInt(parts[0].trim());
                hourMax = Integer.parseInt(parts[1].trim());
            } catch (NumberFormatException ignored) {
                hourMin = -1;
                hourMax = -1;
            }
        }

        Boolean seesSky = section.isSet("sees-sky") ? section.getBoolean("sees-sky") : null;

        return new VariantConditions(
                section.getStringList("worlds"),
                upper(section.getStringList("environments")),
                lower(section.getStringList("biomes")),
                section.getInt("min-y", Integer.MIN_VALUE),
                section.getInt("max-y", Integer.MAX_VALUE),
                section.getDouble("min-temperature", Double.NEGATIVE_INFINITY),
                section.getDouble("max-temperature", Double.POSITIVE_INFINITY),
                hourMin,
                hourMax,
                section.getIntegerList("moon-phases"),
                section.getString("weather"),
                upper(section.getStringList("difficulties")),
                section.getStringList("regions"),
                lower(section.getStringList("structures")),
                lower(section.getStringList("tags")),
                lower(section.getStringList("not-tags")),
                seesSky,
                upper(section.getStringList("nearby-blocks")),
                section.getInt("min-player-level", -1),
                section.getInt("max-player-level", -1));
    }

    private static List<String> upper(List<String> values) {
        return values.stream().map(v -> v.trim().toUpperCase(Locale.ROOT)).toList();
    }

    private static List<String> lower(List<String> values) {
        return values.stream().map(v -> v.trim().toLowerCase(Locale.ROOT)).toList();
    }

}
