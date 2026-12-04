package com.sack.rpgroll.combat.config;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.common.content.ContentParser;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Lee {@code combos/<familia>.yml}. */
public final class MovesetParser implements ContentParser<Moveset> {

    @Override
    public Moveset parse(YamlConfiguration config) {

        String id = WeaponParser.id(config, "familia");

        Map<AttackKind, AttackDef> special = new EnumMap<>(AttackKind.class);
        for (AttackKind kind : AttackKind.values()) {
            String key = kind.name().toLowerCase(Locale.ROOT);
            ConfigurationSection attack = kind == AttackKind.LIGHT ? null : config.getConfigurationSection(key);
            if (attack != null) {
                special.put(kind, AttackParser.parse(id, key, attack));
            }
        }

        ConfigurationSection swing = config.getConfigurationSection("swing");

        return new Moveset(id, config.getString("display-name", id), config.getBoolean("two-handed"),
                config.getInt("combo-window", 12), AttackParser.list(id, config, "light"),
                AttackParser.list(id, config, "dual"), special, swing == null ? null
                        : new Moveset.Swing(swing.getString("type", "whack").toLowerCase(Locale.ROOT),
                                Math.max(1, swing.getInt("duration", 6))));
    }
}
