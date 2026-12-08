package com.sack.rpgroll.combat.config;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.HitShape;
import com.sack.rpgroll.combat.model.OnHit;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Lee un ataque. Los errores dicen de qué ataque son ({@code familia/ataque}). */
final class AttackParser {

    private static final double MAX_REACH = 12;

    private AttackParser() {
    }

    static List<AttackDef> list(String family, ConfigurationSection config, String key) {
        List<AttackDef> out = new ArrayList<>();
        for (ConfigurationSection attack : sections(config, key)) {
            out.add(parse(family, attack.getString("id", key + (out.size() + 1)), attack));
        }
        return out;
    }

    static AttackDef parse(String family, String id, ConfigurationSection c) {

        String where = family + "/" + id;
        AttackDef.Builder b = AttackDef.builder(id, shape(where, c));

        ifSet(c, "windup", () -> b.windup(atLeast(where, c, "windup", 1)));
        ifSet(c, "hits", () -> b.hits(atLeast(where, c, "hits", 1)));
        ifSet(c, "hit-interval", () -> b.hitInterval(atLeast(where, c, "hit-interval", 1)));
        ifSet(c, "recovery", () -> b.recovery(atLeast(where, c, "recovery", 1)));
        ifSet(c, "max-targets", () -> b.maxTargets(atLeast(where, c, "max-targets", 1)));
        ifSet(c, "damage", () -> b.damage(positive(where, c, "damage")));
        ifSet(c, "stamina", () -> b.stamina(positive(where, c, "stamina")));
        ifSet(c, "backstab", () -> b.backstab(positive(where, c, "backstab")));
        ifSet(c, "guard-damage", () -> b.guardDamage(positive(where, c, "guard-damage")));
        ifSet(c, "knockback", () -> b.knockback(c.getDouble("knockback")));
        ifSet(c, "launch", () -> b.launch(c.getDouble("launch")));
        ifSet(c, "lunge", () -> b.lunge(c.getDouble("lunge")));
        ifSet(c, "unstoppable", () -> b.unstoppable(c.getBoolean("unstoppable")));
        ifSet(c, "off-hand", () -> b.offHand(c.getBoolean("off-hand")));
        ifSet(c, "charge-ticks", () -> b.charge(atLeast(where, c, "charge-ticks", 1),
                c.getDouble("charge-damage", 1.5)));
        ifSet(c, "mastery", () -> b.mastery(atLeast(where, c, "mastery", 0)));
        ifSet(c, "cooldown", () -> b.cooldown(atLeast(where, c, "cooldown", 0)));
        ifSet(c, "heal", () -> {
            double heal = c.getDouble("heal");
            if (heal < 0 || heal > 1) {
                throw new IllegalArgumentException(where + ": heal va de 0 a 1 (es " + heal + ")");
            }
            b.heal(heal);
        });
        b.spell(c.getString("spell"));
        b.sound(c.getString("sound"));
        b.onHit(sections(c, "on-hit").stream().map(h -> onHit(where, h)).toList());

        return b.build();
    }

    private static HitShape shape(String where, ConfigurationSection c) {

        double reach = c.getDouble("reach", 3);
        if (reach < 0 || reach > MAX_REACH) {
            throw new IllegalArgumentException(where + ": reach va de 0 a " + (int) MAX_REACH + " (es " + reach + ")");
        }
        String shape = c.getString("shape", "arc").toLowerCase(Locale.ROOT);
        return switch (shape) {
            case "arc" -> HitShape.arc(reach, c.getDouble("angle", 90), c.getDouble("height", 1.5));
            case "thrust" -> HitShape.thrust(reach, c.getDouble("radius", 0.25));
            case "slam" -> HitShape.slam(reach, c.getDouble("radius", 2));
            default -> throw new IllegalArgumentException(
                    where + ": shape «" + shape + "» no existe (arc, thrust, slam)");
        };
    }

    private static OnHit onHit(String where, ConfigurationSection c) {

        String effect = c.getString("effect");
        String potion = c.getString("potion");
        if ((effect == null) == (potion == null)) {
            throw new IllegalArgumentException(where + ": cada on-hit lleva effect o potion, y solo uno");
        }
        return new OnHit(effect, potion == null ? null : potion.toLowerCase(Locale.ROOT),
                Math.clamp(c.getDouble("chance", 100) / 100, 0, 1), c.getInt("ticks", effect == null ? 40 : 0),
                c.getInt("amplifier", 0));
    }

    private static void ifSet(ConfigurationSection c, String key, Runnable set) {
        if (c.isSet(key)) {
            set.run();
        }
    }

    private static int atLeast(String where, ConfigurationSection c, String key, int min) {
        int value = c.getInt(key);
        if (value < min) {
            throw new IllegalArgumentException(where + ": " + key + " tiene que ser " + min + " o más");
        }
        return value;
    }

    private static double positive(String where, ConfigurationSection c, String key) {
        double value = c.getDouble(key);
        if (value < 0) {
            throw new IllegalArgumentException(where + ": " + key + " no puede ser negativo");
        }
        return value;
    }

    /** Una lista de mapas de YAML, cada uno como sección. */
    private static List<ConfigurationSection> sections(ConfigurationSection config, String key) {
        List<ConfigurationSection> out = new ArrayList<>();
        for (Map<?, ?> map : config.getMapList(key)) {
            out.add(new MemoryConfiguration().createSection("x", map));
        }
        return out;
    }
}
