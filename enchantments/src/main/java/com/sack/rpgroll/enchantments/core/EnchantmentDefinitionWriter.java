package com.sack.rpgroll.enchantments.core;

import com.sack.rpgroll.common.yaml.YamlSaver;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/** Serializa un {@link CustomEnchantment} completo de vuelta a YAML — inverso de {@link EnchantmentParser}. */
public class EnchantmentDefinitionWriter {

    private final File folder;
    private final Logger logger;

    public EnchantmentDefinitionWriter(File folder, Logger logger) {
        this.folder = folder;
        this.logger = logger;
    }

    public void save(CustomEnchantment enchantment) {

        YamlConfiguration config = new YamlConfiguration();

        config.set("id", enchantment.id());
        config.set("display-name", enchantment.displayName());
        config.set("rarity", enchantment.rarity().name());
        config.set("max-level", enchantment.maxLevel());

        CustomEnchantment.Extras extras = enchantment.extras();
        config.set("chance", extras.chance().isEmpty() ? enchantment.chance() : extras.chance());

        if (!extras.description().isEmpty()) {
            config.set("description", extras.description());
        }
        if (!extras.cooldown().isEmpty()) {
            config.set("cooldown", extras.cooldown());
        }
        if (!extras.slots().isEmpty()) {
            config.set("slots", extras.slots().stream().map(Enum::name).sorted().toList());
        }

        List<String> categories = new ArrayList<>();
        enchantment.categories().forEach(c -> categories.add(c.name()));
        config.set("categories", categories);

        List<String> allowedItems = new ArrayList<>();
        enchantment.allowedItems().forEach(m -> allowedItems.add(m.name()));
        config.set("allowed-items", allowedItems);

        config.set("conflicts", enchantment.conflicts());

        List<String> triggers = new ArrayList<>();
        enchantment.triggers().forEach(t -> triggers.add(t.name()));
        config.set("trigger", triggers);

        config.set("conditions", enchantment.conditions());

        for (var levelEntry : enchantment.levelData().entrySet()) {
            for (var dataEntry : levelEntry.getValue().entrySet()) {
                config.set("levels." + levelEntry.getKey() + "." + dataEntry.getKey(), dataEntry.getValue());
            }
        }

        config.set("effects", effects(enchantment.effects()));

        if (!extras.abilities().isEmpty()) {
            List<Map<String, Object>> abilities = new ArrayList<>();
            for (Ability ability : extras.abilities()) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("trigger", ability.triggers().stream().map(Enum::name).sorted().toList());
                map.put("conditions", ability.conditions());
                map.put("chance", ability.chance());
                map.put("cooldown", ability.cooldown());
                map.put("effects", effects(ability.effects()));
                abilities.add(map);
            }
            config.set("abilities", abilities);
        }

        try {
            if (!folder.exists()) {
                folder.mkdirs();
            }
            YamlSaver.save(config, new File(folder, enchantment.id() + ".yml"));
        } catch (IOException e) {
            logger.warning("✘ Error guardando encantamiento '" + enchantment.id() + "': " + e.getMessage());
        }
    }

    private static List<Map<String, Object>> effects(List<EnchantEffect> effects) {

        List<Map<String, Object>> out = new ArrayList<>();

        for (EnchantEffect effect : effects) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("type", effect.type().name());
            map.putAll(new java.util.TreeMap<>(effect.params()));
            out.add(map);
        }

        return out;
    }

}
