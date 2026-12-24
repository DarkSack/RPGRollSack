package com.sack.rpgroll.mobs.flight;

import com.sack.rpgroll.mobs.attack.AttackParser;

import org.bukkit.configuration.ConfigurationSection;

/** Lee {@code flight:}. */
public final class FlightParser {

    private FlightParser() {
    }

    /** {@code null} si no vuela. */
    public static FlightDefinition parse(ConfigurationSection section) {
        return section == null ? null : new FlightDefinition(section.getDouble("height", 7),
                section.getDouble("speed", 0.5), AttackParser.millis(section.getString("air"), 10_000),
                AttackParser.millis(section.getString("ground"), 14_000), section.getDouble("knock-down", 6),
                AttackParser.millis(section.getString("stunned"), 4000));
    }

}
