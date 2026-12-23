package com.sack.rpgroll.mobs.encounter;

import org.bukkit.configuration.ConfigurationSection;

/** {@code encounters:} de performance.yml: peleas a la vez en el servidor y minutos que dura una como mucho. */
public record EncounterLimits(int maxActive, int maxMinutes) {

    public static EncounterLimits from(ConfigurationSection yaml) {
        return new EncounterLimits(yaml.getInt("encounters.max-active", 3), yaml.getInt("encounters.max-minutes", 30));
    }

}
