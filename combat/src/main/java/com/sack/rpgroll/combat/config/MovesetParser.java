package com.sack.rpgroll.combat.config;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.Guard;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.combat.model.Ranged;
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
                special.put(kind, AttackParser.parse(id, attack.getString("id", key), attack));
            }
        }

        ConfigurationSection swing = config.getConfigurationSection("swing");

        return new Moveset(id, config.getString("display-name", id), config.getBoolean("two-handed"),
                config.getInt("combo-window", 12), AttackParser.list(id, config, "light"),
                AttackParser.list(id, config, "dual"), special, swing == null ? null
                        : new Moveset.Swing(swing.getString("type", "whack").toLowerCase(Locale.ROOT),
                                Math.max(1, swing.getInt("duration", 6))),
                guard(id, config.getConfigurationSection("guard")), ranged(id, config.getConfigurationSection("ranged")));
    }

    private static Ranged ranged(String family, ConfigurationSection c) {
        if (c == null) {
            return null;
        }
        try {
            return new Ranged(c.getInt("draw-ticks", 20), c.getDouble("damage", 1), c.getDouble("velocity", 1),
                    c.getInt("pierce", 0), c.getDouble("stamina", 0));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(family + "/ranged: " + e.getMessage(), e);
        }
    }

    private static Guard guard(String family, ConfigurationSection c) {

        if (c == null) {
            return null;
        }
        String where = family + "/guard";
        Guard d = Guard.DEFAULT;
        double reduction = c.getDouble("reduction", d.reduction());
        double angle = c.getDouble("angle", d.angle());
        double stamina = c.getDouble("stamina", d.stamina());
        int parry = c.getInt("parry-window", d.parryWindow());
        int raise = c.getInt("raise-ticks", d.raiseTicks());
        double axe = c.getDouble("axe-disable", d.axeDisable());
        if (reduction < 0 || reduction > 1) {
            throw new IllegalArgumentException(where + ": reduction va de 0 a 1 (es " + reduction + ")");
        }
        if (angle <= 0 || angle > 360) {
            throw new IllegalArgumentException(where + ": angle va de 1 a 360 (es " + angle + ")");
        }
        if (stamina < 0 || parry < 0 || raise < 0 || axe < 0) {
            throw new IllegalArgumentException(where + ": stamina, parry-window, raise-ticks y axe-disable no pueden "
                    + "ser negativos");
        }
        return new Guard(reduction, angle, stamina, parry, raise, axe);
    }
}
