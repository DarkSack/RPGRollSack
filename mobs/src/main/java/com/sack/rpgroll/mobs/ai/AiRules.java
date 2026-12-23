package com.sack.rpgroll.mobs.ai;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * {@code ai/_rules.yml}: el perfil de cada tipo cuando nadie escribe otro, a qué criaturas se aplica y los topes.
 *
 * @param perPass criaturas que deciden como mucho en cada pasada (dos ticks)
 * @param active  solo piensan con un jugador a esta distancia
 */
public record AiRules(Map<EntityType, String> types, Set<Origin> applies, int perPass, double active,
        Set<String> problems) {

    /** De dónde salió la criatura. */
    public enum Origin {
        /** De {@code mobs/}, una variante o una élite. */
        OWN,
        /** La sacó otro plugin. */
        PLUGIN,
        NATURAL,
        /** De un generador: las granjas no cambian. */
        SPAWNER
    }

    /** Hasta dónde se puede llevar a un tipo. */
    public enum Control {
        /** Con objetivos de Paper. */
        FULL,
        /** Elige objetivo y camino, sin objetivos de Paper: el juego lo mueve con otro sistema. */
        WALK,
        /** Elige a quién atacar y esquiva; moverse lo hace el juego, a saltos o volando. */
        AIM,
        NONE
    }

    private static final Set<EntityType> WALKERS = EnumSet.of(EntityType.PIGLIN, EntityType.PIGLIN_BRUTE,
            EntityType.HOGLIN, EntityType.ZOGLIN);
    private static final Set<EntityType> AIMERS = EnumSet.of(EntityType.SLIME, EntityType.MAGMA_CUBE, EntityType.BLAZE,
            EntityType.GHAST, EntityType.PHANTOM, EntityType.VEX);

    /**
     * Los que no se pueden llevar del todo: unos deciden con otro sistema del juego (piglins, warden, breeze) y otros no andan
     * por el suelo como los demás.
     */
    private static final Set<EntityType> OWN_MIND = EnumSet.of(EntityType.PIGLIN, EntityType.PIGLIN_BRUTE,
            EntityType.HOGLIN, EntityType.ZOGLIN, EntityType.WARDEN, EntityType.BREEZE, EntityType.SLIME,
            EntityType.MAGMA_CUBE, EntityType.PHANTOM, EntityType.GHAST, EntityType.VEX, EntityType.SHULKER,
            EntityType.ENDER_DRAGON, EntityType.WITHER, EntityType.BLAZE, EntityType.GUARDIAN,
            EntityType.ELDER_GUARDIAN, EntityType.BAT, EntityType.SQUID, EntityType.GLOW_SQUID, EntityType.ALLAY,
            EntityType.PARROT, EntityType.BEE, EntityType.VILLAGER, EntityType.AXOLOTL, EntityType.FROG,
            EntityType.GOAT, EntityType.CAMEL, EntityType.ARMADILLO, EntityType.SNIFFER);

    public static boolean steerable(EntityType type) {
        return !OWN_MIND.contains(type);
    }

    /** @param own de {@code mobs/}: a los piglins y hoglins solo se les lleva si son nuestros */
    public static Control control(EntityType type, boolean own) {
        return !OWN_MIND.contains(type) ? Control.FULL : AIMERS.contains(type) ? Control.AIM
                : own && WALKERS.contains(type) ? Control.WALK : Control.NONE;
    }

    public static AiRules from(ConfigurationSection file) {

        Map<EntityType, String> types = new EnumMap<>(EntityType.class);
        Set<Origin> applies = EnumSet.of(Origin.OWN);
        Set<String> problems = new HashSet<>();
        if (file == null) {
            return new AiRules(types, applies, 40, 48, problems);
        }
        ConfigurationSection list = file.getConfigurationSection("types");
        if (list != null) {
            for (String profile : list.getKeys(false)) {
                for (String name : list.getStringList(profile)) {
                    type(name).filter(type -> control(type, false) != Control.NONE).ifPresentOrElse(
                            type -> types.put(type, profile.toLowerCase(Locale.ROOT)),
                            () -> problems.add("types." + profile + ": " + name + " no existe o decide por su cuenta"));
                }
            }
        }
        if (file.getBoolean("apply.plugins", true)) {
            applies.add(Origin.PLUGIN);
        }
        if (file.getBoolean("apply.natural", false)) {
            applies.add(Origin.NATURAL);
        }
        if (file.getBoolean("apply.spawners", false)) {
            applies.add(Origin.SPAWNER);
        }
        return new AiRules(types, applies, Math.clamp(file.getInt("performance.per-pass", 40), 1, 1000),
                Math.clamp(file.getDouble("performance.active-radius", 48), 8, 128), problems);
    }

    private static Optional<EntityType> type(String name) {
        try {
            return Optional.of(EntityType.valueOf(name.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public Optional<String> profile(EntityType type, Origin origin) {
        return applies.contains(origin) ? Optional.ofNullable(types.get(type)) : Optional.empty();
    }

}
