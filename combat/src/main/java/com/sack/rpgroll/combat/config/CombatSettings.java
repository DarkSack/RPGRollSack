package com.sack.rpgroll.combat.config;

import com.sack.rpgroll.combat.damage.DamageRules;
import com.sack.rpgroll.combat.engine.Fighter;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Los ajustes de {@code config.yml}, {@code combat.yml}, {@code stamina.yml}, {@code pvp.yml} y
 * {@code defense.yml}.
 */
public record CombatSettings(Set<String> disabledWorlds, Fighter.Timing timing, double plungeMinFall,
        boolean attackOnBlockClick, double hitboxMargin, Interrupt interrupt, boolean hostileOnly,
        boolean ignoreInvulnerability, DamageRules rules, boolean trail, boolean chargeCue, Stamina stamina, Pvp pvp,
        Defense defense, Speed speed, double maxPenetration) {

    /** Entre qué ritmos se queda la velocidad de ataque de un jugador; 1 y 1 la apagan. */
    public record Speed(double min, double max) {
    }

    public enum StaminaSource { AUTO, EXTRAS, INTERNAL, NONE }

    /**
     * @param minDamage     daño final desde el que un golpe recibido corta la preparación
     * @param immunityTicks ticks tras un corte en los que no se corta otro
     */
    public record Interrupt(boolean enabled, int lockTicks, double minDamage, int immunityTicks) {
    }

    /**
     * {@code max}, {@code regenPerSecond} y {@code regenDelayTicks} son de la stamina propia; {@code refundPerSecond} y
     * {@code refundDelayTicks}, lo que se devuelve a la de Extras de lo que gasta la pelea.
     */
    public record Stamina(StaminaSource source, double costMultiplier, double max, double regenPerSecond,
            int regenDelayTicks, double refundPerSecond, int refundDelayTicks) {
    }

    public record Pvp(boolean enabled, boolean friendlyFire, double knockback) {
    }

    /**
     * {@code defense.yml}.
     *
     * @param guardDurability lo que se gasta un arma por golpe parado
     * @param staggerTicks    lo que queda aturdido quien choca con un parry
     */
    public record Defense(boolean guardEnabled, double guardStaminaPerDamage, boolean guardProjectiles,
            int guardDurability, int breakCooldownTicks, int breakSlownessTicks, boolean parryEnabled,
            int parryRechargeTicks, int staggerTicks, int counterWindowTicks, double counterDamage, Dodge dodge) {
    }

    public record Dodge(boolean enabled, int doubleTapTicks, double strength, double lift, int invulnerableTicks,
            double stamina, int cooldownTicks, boolean inAir, boolean cancelRecovery, boolean perfectCounter) {
    }

    /** Sin {@code defense.yml}: la defensa con sus valores de fábrica. */
    public static CombatSettings from(ConfigurationSection config, ConfigurationSection combat,
                                      ConfigurationSection stamina, ConfigurationSection pvp) {
        return from(config, combat, stamina, pvp, new MemoryConfiguration());
    }

    public static CombatSettings from(ConfigurationSection config, ConfigurationSection combat,
                                      ConfigurationSection stamina, ConfigurationSection pvp,
                                      ConfigurationSection defense) {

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
                        atLeastZero(combat, "interrupt.min-damage", 1),
                        Math.max(0, combat.getInt("interrupt.immunity-ticks", 30))),
                !combat.getString("secondary-targets", "hostile").equalsIgnoreCase("all"),
                combat.getBoolean("ignore-invulnerability", true),
                rules,
                combat.getBoolean("visuals.trail", true),
                combat.getBoolean("visuals.charge-cue", true),
                new Stamina(source(stamina.getString("source", "auto")), atLeastZero(stamina, "cost-multiplier", 1),
                        Math.max(1, stamina.getDouble("internal.max", 100)),
                        atLeastZero(stamina, "internal.regen-per-second", 15),
                        Math.max(0, stamina.getInt("internal.regen-delay-ticks", 20)),
                        atLeastZero(stamina, "extras.refund-per-second", 15),
                        Math.max(0, stamina.getInt("extras.refund-delay-ticks", 20))),
                new Pvp(pvp.getBoolean("enabled", true), pvp.getBoolean("friendly-fire", false),
                        pvp.getDouble("knockback", 1)),
                defense(defense),
                speed(Math.max(0.1, combat.getDouble("attack-speed.min", 0.5)), combat.getDouble("attack-speed.max", 2)),
                Math.clamp(combat.getDouble("damage.max-penetration", 75), 0, 100));
    }

    private static Speed speed(double min, double max) {
        return new Speed(min, Math.max(min, max));
    }

    private static Defense defense(ConfigurationSection d) {
        return new Defense(
                d.getBoolean("guard.enabled", true),
                atLeastZero(d, "guard.stamina-per-damage", 1.5),
                d.getBoolean("guard.projectiles", true),
                ticks(d, "guard.durability", 1),
                ticks(d, "guard.break.cooldown-ticks", 60),
                ticks(d, "guard.break.slowness-ticks", 30),
                d.getBoolean("parry.enabled", true),
                ticks(d, "parry.recharge-ticks", 10),
                ticks(d, "parry.stagger-ticks", 20),
                ticks(d, "counter.window-ticks", 20),
                atLeastZero(d, "counter.damage", 1.5),
                new Dodge(d.getBoolean("dodge.enabled", true),
                        Math.max(1, d.getInt("dodge.double-tap-ticks", 6)),
                        atLeastZero(d, "dodge.strength", 0.9),
                        atLeastZero(d, "dodge.lift", 0.2),
                        ticks(d, "dodge.invulnerable-ticks", 6),
                        atLeastZero(d, "dodge.stamina", 15),
                        ticks(d, "dodge.cooldown-ticks", 16),
                        d.getBoolean("dodge.in-air", false),
                        d.getBoolean("dodge.cancel-recovery", true),
                        d.getBoolean("dodge.perfect-counter", true)));
    }

    private static int ticks(ConfigurationSection c, String key, int fallback) {
        return Math.max(0, c.getInt(key, fallback));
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
