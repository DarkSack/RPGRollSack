package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.mobs.overhaul.variant.Forbid;
import com.sack.rpgroll.mobs.overhaul.variant.HideSettings;

import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/** Lee un YAML de {@code traits/}. Un nombre que no existe en el juego es un error que dice cuál. */
public class TraitParser implements ContentParser<TraitDefinition> {

    @Override
    public TraitDefinition parse(YamlConfiguration config) {

        String id = config.getString("id");
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("rasgo sin campo obligatorio 'id'");
        }
        id = id.trim().toLowerCase(Locale.ROOT);

        Set<DamageCause> immuneTo = EnumSet.noneOf(DamageCause.class);
        for (String cause : config.getStringList("immune-to")) {
            immuneTo.add(constant(DamageCause.class, cause, id));
        }

        Set<Forbid> forbid = EnumSet.noneOf(Forbid.class);
        for (String name : config.getStringList("forbid")) {
            String trait = id;
            forbid.add(Forbid.of(name).orElseThrow(() -> new IllegalArgumentException(
                    "rasgo '" + trait + "': forbid no conoce '" + name + "'")));
        }

        ConfigurationSection sound = config.getConfigurationSection("fuse-sound");
        ConfigurationSection leap = config.getConfigurationSection("leap");
        ConfigurationSection hide = config.getConfigurationSection("hide");
        ConfigurationSection blink = config.getConfigurationSection("blink");
        ConfigurationSection regen = config.getConfigurationSection("regen");
        ConfigurationSection flee = config.getConfigurationSection("flee");
        ConfigurationSection alarm = config.getConfigurationSection("alarm");
        ConfigurationSection trail = config.getConfigurationSection("trail");

        return new TraitDefinition(
                id,
                immuneTo,
                config.getStringList("effects"),
                config.getBoolean("silent", false),
                sound == null ? null : new TraitDefinition.FuseSound(
                        sound.getString("sound", "entity.creeper.primed"), (float) sound.getDouble("volume", 1),
                        (float) sound.getDouble("pitch", 1), sound.getInt("last-ticks", 20)),
                leap == null ? null : new TraitDefinition.Leap(leap.getDouble("height", 0.62),
                        leap.getDouble("push", 0.3), leap.getDouble("min-distance", 2)),
                hide == null ? null : HideSettings.from(hide, HideSettings.LEGACY, "rasgo '" + id + "'"),
                config.getDouble("reflect-projectiles", 0),
                blink == null ? null : new TraitDefinition.Blink(Math.max(1, blink.getInt("min-distance", 4)),
                        Math.max(1, blink.getInt("max-distance", 8)), particle(blink, id),
                        blink.getInt("particle-count", 20), blink.getInt("tries", 8)),
                regen == null ? null : new TraitDefinition.Regen(regen.getString("tag"),
                        regen.getDouble("health-per-second", 1), regen.getInt("after-damage-seconds", 0)),
                trail == null ? null : new TraitDefinition.Trail(particle(trail, id), trail.getInt("count", 4)),
                flee == null ? null : new TraitDefinition.Flee(flee.getDouble("distance", 10),
                        flee.getDouble("sneaking-distance", 4), flee.getDouble("speed", 1.4),
                        flee.getDouble("up", 0)),
                alarm == null ? null : new TraitDefinition.Alarm(alarm.getDouble("distance", 16),
                        Math.max(1, alarm.getInt("every-seconds", 6)), alarm.getString("sound", "block.note_block.bell"),
                        (float) alarm.getDouble("volume", 1), (float) alarm.getDouble("pitch", 1)),
                forbid);
    }

    private static Particle particle(ConfigurationSection section, String id) {
        String name = section.getString("particle");
        return name == null || name.isBlank() ? null : constant(Particle.class, name, id);
    }

    private static <E extends Enum<E>> E constant(Class<E> type, String name, String id) {
        try {
            return Enum.valueOf(type, name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("rasgo '" + id + "': no existe '" + name + "' ("
                    + type.getSimpleName() + ")");
        }
    }

}
