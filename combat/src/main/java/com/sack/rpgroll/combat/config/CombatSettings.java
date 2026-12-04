package com.sack.rpgroll.combat.config;

import com.sack.rpgroll.combat.damage.DamageRules;
import com.sack.rpgroll.combat.engine.Fighter;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Los ajustes de {@code config.yml}, {@code combat.yml}, {@code stamina.yml} y {@code pvp.yml}. */
public record CombatSettings(Set<String> disabledWorlds, Fighter.Timing timing, double plungeMinFall,
        boolean attackOnBlockClick, double hitboxMargin, Interrupt interrupt, boolean hostileOnly,
        boolean ignoreInvulnerability, DamageRules rules, boolean trail, boolean chargeCue, Stamina stamina, Pvp pvp) {

    public enum StaminaSource { AUTO, EXTRAS, INTERNAL, NONE }

    /** @param minDamage daño final desde el que un golpe recibido corta la preparación */
    public record Interrupt(boolean enabled, int lockTicks, double minDamage) {
    }

    /** {@code max}, {@code regenPerSecond} y {@code regenDelayTicks} son de la stamina propia; la de Extras lleva la suya. */
    public record Stamina(StaminaSource source, double costMultiplier, double max, double regenPerSecond,
            int regenDelayTicks) {
    }

    public record Pvp(boolean enabled, boolean friendlyFire, double knockback) {
    }

    public static CombatSettings from(ConfigurationSection config, ConfigurationSection combat,
                                      ConfigurationSection stamina, ConfigurationSection pvp) {

        DamageRules rules = new DamageRules(
                combat.getBoolean("damage.remove-vanilla-critical", true),
                atLeastZero(combat, "damage.busy-off-hand", 0.6),
                atLeastZero(stamina, "exhausted-damage", 0.5),
                atLeastZero(combat, "damage.falloff", 0.15),
                atLeastZero(combat, "damage.falloff-floor", 0.4),
                atLeastZero(combat, "damage.pve", 1),
                atLeastZero(pvp, "damage", 0.8),
                atLeastZero(combat, "damage.max-hit", 0));

        return new CombatSettings(
                config.getStringList("disabled-worlds").stream().map(w -> w.toLowerCase(Locale.ROOT))
                        .collect(Collectors.toUnmodifiableSet()),
                new Fighter.Timing(Math.max(1, combat.getInt("timing.input-gap-ticks", 2)),
                        Math.max(0, combat.getInt("timing.buffer-ticks", 5))),
                combat.getDouble("plunge-min-fall", 1.5),
                combat.getBoolean("attack-when-clicking-blocks", true),
                Math.clamp(combat.getDouble("hitbox-margin", 0.15), 0, 1),
                new Interrupt(combat.getBoolean("interrupt.enabled", true),
                        Math.max(0, combat.getInt("interrupt.lock-ticks", 8)),
                        atLeastZero(combat, "interrupt.min-damage", 1)),
                !combat.getString("secondary-targets", "hostile").equalsIgnoreCase("all"),
                combat.getBoolean("ignore-invulnerability", true),
                rules,
                combat.getBoolean("visuals.trail", true),
                combat.getBoolean("visuals.charge-cue", true),
                new Stamina(source(stamina.getString("source", "auto")), atLeastZero(stamina, "cost-multiplier", 1),
                        Math.max(1, stamina.getDouble("internal.max", 100)),
                        atLeastZero(stamina, "internal.regen-per-second", 10),
                        Math.max(0, stamina.getInt("internal.regen-delay-ticks", 20))),
                new Pvp(pvp.getBoolean("enabled", true), pvp.getBoolean("friendly-fire", false),
                        pvp.getDouble("knockback", 1)));
    }

    public boolean enabledIn(String world) {
        return !disabledWorlds.contains(world.toLowerCase(Locale.ROOT));
    }

    private static double atLeastZero(ConfigurationSection c, String key, double fallback) {
        return Math.max(0, c.getDouble(key, fallback));
    }

    private static StaminaSource source(String name) {
        for (StaminaSource s : StaminaSource.values()) {
            if (s.name().equalsIgnoreCase(name.trim())) {
                return s;
            }
        }
        return StaminaSource.AUTO;
    }
}
