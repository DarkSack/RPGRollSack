package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.mobs.core.MobParser;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Lee un YAML de {@code elites/}. Solo {@code id} es obligatorio. */
public class EliteParser implements ContentParser<EliteDefinition> {

    /** Nada resiste más que esto, escriba lo que escriba el archivo. */
    static final double MAX_RESISTANCE = 80;

    private final MobParser mobParser = new MobParser();

    @Override
    public EliteDefinition parse(YamlConfiguration config) {

        String id = config.getString("id", "").trim().toLowerCase(Locale.ROOT);
        if (!id.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("modificador de élite con 'id' vacío o con algo más que a-z, 0-9, _ . -: '"
                    + id + "'");
        }

        List<String> warnings = new ArrayList<>();
        Map<String, Double> resistances = mobParser.parseNumberMap(config.getConfigurationSection("resistances"));
        resistances.replaceAll((type, value) -> {
            if (value > MAX_RESISTANCE) {
                warnings.add("resistances." + type + " " + value + " pasa del tope: se usa " + MAX_RESISTANCE);
                return MAX_RESISTANCE;
            }
            return value;
        });

        String name = config.getString("name", id);
        return new EliteDefinition(id, name, Math.max(0, config.getDouble("weight", 1)),
                config.getStringList("exclude-entities").stream().map(e -> e.trim().toUpperCase(Locale.ROOT))
                        .collect(Collectors.toSet()),
                config.getBoolean("no-model"),
                mobParser.parseNumberMap(config.getConfigurationSection("add")),
                mobParser.parseNumberMap(config.getConfigurationSection("multipliers")),
                Math.max(0, config.getDouble("damage", 1)), Math.max(0, config.getDouble("heals-per-second", 0)),
                config.getString("particle"),
                new VariantDefinition("elite:" + id, "", "elite", name, null, null, null, null,
                        config.getStringList("abilities"), null, config.getStringList("traits"), null, false, null,
                        null, resistances, null, false, null, warnings),
                config.isString("ai-profile") ? config.getString("ai-profile").trim().toLowerCase(Locale.ROOT) : null);
    }

}
