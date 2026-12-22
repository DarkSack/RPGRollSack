package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.mobs.attack.AttackParser;

import org.bukkit.configuration.file.YamlConfiguration;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Lee un archivo de {@code encounters/}. */
public final class EncounterParser implements ContentParser<EncounterDefinition> {

    @Override
    public EncounterDefinition parse(YamlConfiguration yaml) {

        String id = required(yaml, "id", "?");
        Set<String> biomes = new HashSet<>();
        for (String biome : yaml.getStringList("biomes")) {
            biomes.add(biome.trim().toLowerCase(Locale.ROOT).replace("minecraft:", ""));
        }
        String time = yaml.getString("time", "ANY").trim().toUpperCase(Locale.ROOT);
        try {
            EncounterDefinition.Time.valueOf(time);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("altar '" + id + "': time es ANY, DAY o NIGHT, no " + time);
        }
        String center = required(yaml, "altar.center", id).toUpperCase(Locale.ROOT);
        return new EncounterDefinition(id, required(yaml, "mob", id),
                yaml.getString("icon", center).toUpperCase(Locale.ROOT), center,
                required(yaml, "altar.corners", id).toUpperCase(Locale.ROOT), required(yaml, "offering.item", id),
                Math.max(1, yaml.getInt("offering.amount", 1)), biomes,
                yaml.isSet("min-y") ? yaml.getInt("min-y") : null, yaml.isSet("max-y") ? yaml.getInt("max-y") : null,
                EncounterDefinition.Time.valueOf(time), new HashSet<>(yaml.getStringList("regions")),
                yaml.getDouble("arena.radius", 20), yaml.getInt("arena.min-open-height", 5),
                yaml.getString("arena.particle", "SOUL_FIRE_FLAME"),
                yaml.getDouble("health-per-extra-player", 0.6),
                AttackParser.millis(yaml.getString("player-cooldown"), 1_800_000),
                yaml.getDouble("min-contribution", 5), yaml.getBoolean("allow-protected", false));
    }

    private static String required(YamlConfiguration yaml, String key, String id) {
        String value = yaml.getString(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("altar '" + id + "' sin campo obligatorio '" + key + "'");
        }
        return value.trim();
    }

}
